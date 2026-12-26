package com.aiqgen.llm.support;

import com.aiqgen.common.enums.ErrorCode;
import com.aiqgen.common.exception.BizException;
import com.aiqgen.llm.entity.LlmCallLog;
import com.aiqgen.llm.mapper.LlmCallLogMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * LLM 客户端（OpenAI 兼容协议）：
 * - 超时控制（connect 10s / read = 配置 timeoutMs）；
 * - 失败指数退避重试 2 次，仍失败抛 50010（超时抛 50020）；
 * - 每次调用（成功/失败）全量落 llm_call_log（apiKey 不落日志，仅在请求头）；
 * - Mock 模式（aiqgen.llm.mock=true）返回本地假数据，不依赖外网。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LlmClient {

    private static final int MAX_ATTEMPTS = 3;

    private final LlmCallLogMapper callLogMapper;
    private final ObjectMapper objectMapper;

    @Value("${aiqgen.llm.mock:false}")
    private boolean mock;

    public LlmResult chat(CallContext ctx, String systemPrompt, String userPrompt, EffectiveLlmConfig config) {
        if (mock) {
            return mockChat(ctx, systemPrompt, userPrompt, config);
        }
        Map<String, Object> payload = buildPayload(ctx, systemPrompt, userPrompt, config);
        String payloadJson = writeJson(payload);
        long start = System.currentTimeMillis();
        Exception last = null;
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            try {
                String resp = callOnce(config, payloadJson);
                return parseResponse(ctx, config, payloadJson, resp, (int) (System.currentTimeMillis() - start));
            } catch (BizException e) {
                throw e;
            } catch (Exception e) {
                last = e;
                if (attempt < MAX_ATTEMPTS - 1) {
                    sleepBackoff(attempt);
                }
            }
        }
        int duration = (int) (System.currentTimeMillis() - start);
        saveLog(ctx, config.getModel(), payloadJson, null, null, duration, "fail", errorMessage(last));
        throw new BizException(ErrorCode.LLM_CALL_FAILED, "大模型调用失败：" + errorMessage(last));
    }

    // ---------------- 真实调用 ----------------

    private Map<String, Object> buildPayload(CallContext ctx, String systemPrompt, String userPrompt, EffectiveLlmConfig config) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", config.getModel());
        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt == null ? "" : systemPrompt));
        messages.add(Map.of("role", "user", "content", userPrompt == null ? "" : userPrompt));
        payload.put("messages", messages);
        payload.put("temperature", config.getTemperature());
        payload.put("max_tokens", config.getMaxTokens());
        // DeepSeek 等要求：使用 json_object 输出时提示词必须包含 json 字样（连通测试等非 JSON 场景不发送）
        if (ctx.isJsonMode()) {
            payload.put("response_format", Map.of("type", "json_object"));
        }
        return payload;
    }

    private String callOnce(EffectiveLlmConfig config, String payloadJson) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(config.getTimeoutMs() == null ? 60_000 : config.getTimeoutMs());
        RestClient client = RestClient.builder().requestFactory(factory).build();
        try {
            return client.post()
                    .uri(config.getBaseUrl() + "/chat/completions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + config.getApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payloadJson)
                    .retrieve()
                    .body(String.class);
        } catch (Exception e) {
            throw new IllegalStateException(extractApiError(e));
        }
    }

    private String extractApiError(Exception e) {
        String msg = e.getMessage();
        if (msg != null && msg.length() > 300) {
            msg = msg.substring(0, 300);
        }
        return msg;
    }

    private LlmResult parseResponse(CallContext ctx, EffectiveLlmConfig config, String payloadJson,
                                    String resp, int duration) {
        try {
            JsonNode root = objectMapper.readTree(resp);
            String content = root.path("choices").get(0).path("message").path("content").asText(null);
            if (content == null || content.isBlank()) {
                saveLog(ctx, config.getModel(), payloadJson, resp, null, duration, "fail", "返回内容为空");
                throw new BizException(ErrorCode.LLM_CALL_FAILED, "大模型返回内容为空");
            }
            Integer promptTokens = root.path("usage").path("prompt_tokens").asInt(0);
            Integer completionTokens = root.path("usage").path("completion_tokens").asInt(0);
            String model = root.path("model").asText(config.getModel());
            saveLog(ctx, model, payloadJson, resp, promptTokens, duration, "success", null);
            return new LlmResult(content, model, promptTokens, completionTokens, duration);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            saveLog(ctx, config.getModel(), payloadJson, resp, null, duration, "fail", "响应解析失败：" + e.getMessage());
            throw new BizException(ErrorCode.LLM_CALL_FAILED, "大模型响应解析失败");
        }
    }

    private void sleepBackoff(int attempt) {
        try {
            Thread.sleep(500L * (attempt + 1));
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }

    private String errorMessage(Exception e) {
        if (e == null) {
            return "未知错误";
        }
        String msg = e.getMessage();
        return msg == null ? e.getClass().getSimpleName() : msg;
    }

    // ---------------- Mock ----------------

    private LlmResult mockChat(CallContext ctx, String systemPrompt, String userPrompt, EffectiveLlmConfig config) {
        String json = buildMockQuestions(ctx.getQuestionCount() == null ? 1 : ctx.getQuestionCount(),
                ctx.getQuestionType() == null ? "single" : ctx.getQuestionType());
        saveLog(ctx, "mock", userPrompt, json, 0, 5, "success", null);
        return new LlmResult(json, "mock", 0, 0, 5);
    }

    private String buildMockQuestions(int count, String type) {
        List<Map<String, Object>> questions = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            Map<String, Object> q = new LinkedHashMap<>();
            q.put("type", type);
            switch (type) {
                case "single" -> {
                    q.put("stem", "【Mock 示例题 " + i + "】下列关于函数的说法中，正确的是？");
                    q.put("options", List.of(
                            Map.of("key", "A", "text", "选项 A"),
                            Map.of("key", "B", "text", "选项 B"),
                            Map.of("key", "C", "text", "选项 C"),
                            Map.of("key", "D", "text", "选项 D")));
                    q.put("answer", "A");
                }
                case "multiple" -> {
                    q.put("stem", "【Mock 示例题 " + i + "】下列属于多选答案的选项是？");
                    q.put("options", List.of(
                            Map.of("key", "A", "text", "选项 A"),
                            Map.of("key", "B", "text", "选项 B"),
                            Map.of("key", "C", "text", "选项 C"),
                            Map.of("key", "D", "text", "选项 D")));
                    q.put("answer", List.of("A", "C"));
                }
                case "judge" -> {
                    q.put("stem", "【Mock 示例题 " + i + "】命题：1+1=2。");
                    q.put("answer", "T");
                }
                case "fill" -> {
                    q.put("stem", "【Mock 示例题 " + i + "】函数的定义域是 ____，值域是 ____。");
                    q.put("answer", List.of("R", "R"));
                }
                default -> {
                    q.put("stem", "【Mock 示例题 " + i + "】请简述本题考察的知识点。");
                    q.put("answer", "参考答案要点。");
                }
            }
            q.put("analysis", "【Mock】这是解析内容。");
            q.put("knowledgePoints", List.of("知识点"));
            questions.add(q);
        }
        return writeJson(Map.of("questions", questions));
    }

    // ---------------- 日志 ----------------

    private void saveLog(CallContext ctx, String model, String request, String response,
                         Integer promptTokens, int duration, String status, String errorMsg) {
        try {
            LlmCallLog logRow = new LlmCallLog();
            logRow.setTeamId(ctx.getTeamId());
            logRow.setUserId(ctx.getUserId());
            logRow.setBusinessType(ctx.getBusinessType());
            logRow.setTemplateId(ctx.getTemplateId());
            logRow.setRequestContent(request);
            logRow.setResponseContent(response);
            logRow.setModel(model);
            logRow.setPromptTokens(promptTokens);
            logRow.setCompletionTokens(0);
            logRow.setDurationMs(duration);
            logRow.setStatus(status);
            logRow.setErrorMsg(errorMsg);
            callLogMapper.insert(logRow);
        } catch (Exception e) {
            log.error("LLM 调用日志落库失败", e);
        }
    }

    private String writeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            throw new IllegalStateException("JSON 序列化失败", e);
        }
    }
}

package com.aiqgen.llm.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 大模型输出 JSON 容错解析器（五级降级，约束规范/技术栈方案 §3.4）：
 * 1) 直接解析；2) 剥离 ```json 围栏；3) 截取第一个 { 到最后一个 }；
 * 4) 修复截断/多余逗号后解析；5) 正则兜底提取题干。
 */
@Component
@RequiredArgsConstructor
public class JsonRobustParser {

    private static final Set<String> VALID_TYPES = Set.of("single", "multiple", "judge", "fill", "short");
    private static final Pattern STEM_PATTERN =
            Pattern.compile("\"stem\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");

    private final ObjectMapper objectMapper;

    public ParseResult parse(String raw, int requestedCount) {
        String input = raw == null ? "" : raw.trim();
        if (input.isEmpty()) {
            return ParseResult.fail(requestedCount, "模型返回为空");
        }
        // 1. 直接解析
        ParseResult r = tryParseQuestions(input);
        if (r != null) return r;
        // 2. 若整体是一个 JSON 字符串（模型把 JSON 作为字符串值返回），解码一次再解析
        String decoded = decodeStringWrapper(input);
        if (decoded != null) {
            r = tryParseQuestions(decoded);
            if (r != null) return r;
        }
        // 3. 模型常见问题：换行/制表符被写成字面量 \n、\t（非法 JSON），反转义后再解析
        String unescaped = unescapeWhitespace(input);
        if (!unescaped.equals(input)) {
            r = tryParseQuestions(unescaped);
            if (r != null) return r;
            input = unescaped;
        }
        // 4. 剥离 markdown 代码围栏
        r = tryParseQuestions(stripCodeFence(input));
        if (r != null) return r;
        // 5. 截取括号块
        String block = extractBlock(input);
        r = tryParseQuestions(block);
        if (r != null) return r;
        // 6. 修复截断 JSON 再解析
        r = tryParseQuestions(repairJson(block));
        if (r != null) return r;
        // 7. 正则兜底
        r = regexExtract(input);
        if (r != null) return r;
        return ParseResult.fail(requestedCount, "模型输出无法解析为题目 JSON");
    }

    // ---------------- 解析尝试 ----------------

    private ParseResult tryParseQuestions(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(text);
            JsonNode arr;
            if (root.isArray()) {
                arr = root;
            } else if (root.isObject() && root.has("questions") && root.get("questions").isArray()) {
                arr = root.get("questions");
            } else {
                return null;
            }
            List<ParsedQuestion> list = new ArrayList<>();
            for (JsonNode node : arr) {
                ParsedQuestion q = mapQuestion(node);
                if (q != null) {
                    list.add(q);
                }
            }
            // JSON 结构解析成功即返回（哪怕有效题目为 0），不再落入正则兜底
            return new ParseResult(list, list.size(), 0, null);
        } catch (Exception e) {
            return null;
        }
    }

    private ParsedQuestion mapQuestion(JsonNode node) {
        String type = normalizeType(text(node, "type"));
        String stem = text(node, "stem");
        if (type == null || stem == null) {
            return null;
        }
        List<ParsedQuestion.Option> options = new ArrayList<>();
        if (node.has("options") && node.get("options").isArray()) {
            for (JsonNode o : node.get("options")) {
                String key = text(o, "key");
                if (key == null) key = text(o, "label");
                String t = text(o, "text");
                if (t == null) t = text(o, "content");
                if (key != null && t != null) {
                    options.add(new ParsedQuestion.Option(key, t));
                }
            }
        }
        Object answer = normalizeAnswer(type, node.get("answer"));
        if (answer == null) {
            return null;
        }
        String analysis = text(node, "analysis");
        List<String> kps = new ArrayList<>();
        if (node.has("knowledgePoints") && node.get("knowledgePoints").isArray()) {
            for (JsonNode k : node.get("knowledgePoints")) {
                if (k.isTextual()) {
                    kps.add(k.asText());
                }
            }
        }
        ParsedQuestion q = new ParsedQuestion();
        q.setType(type);
        q.setStem(stem);
        q.setOptions(options);
        q.setAnswer(answer);
        q.setAnalysis(analysis);
        q.setKnowledgePoints(kps);
        return q;
    }

    private Object normalizeAnswer(String type, JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }
        switch (type) {
            case "single": {
                String s;
                if (node.isTextual()) s = node.asText().trim();
                else if (node.isArray() && node.size() > 0 && node.get(0).isTextual()) s = node.get(0).asText().trim();
                else return null;
                return s.isBlank() ? null : s;
            }
            case "multiple": {
                List<String> list = new ArrayList<>();
                if (node.isArray()) {
                    for (JsonNode n : node) {
                        if (n.isTextual()) list.add(n.asText().trim());
                    }
                } else if (node.isTextual()) {
                    String s = node.asText().trim();
                    if (!s.isBlank()) list.add(s);
                }
                return list.isEmpty() ? null : list;
            }
            case "judge": {
                String s;
                if (node.isTextual()) {
                    s = node.asText().trim();
                } else if (node.isBoolean()) {
                    return node.asBoolean() ? "T" : "F";
                } else {
                    return null;
                }
                if ("T".equalsIgnoreCase(s) || "TRUE".equalsIgnoreCase(s) || "对".equals(s) || "√".equals(s)) return "T";
                if ("F".equalsIgnoreCase(s) || "FALSE".equalsIgnoreCase(s) || "错".equals(s) || "×".equals(s)) return "F";
                return s.toUpperCase().startsWith("T") ? "T" : "F";
            }
            case "fill": {
                List<String> list = new ArrayList<>();
                if (node.isArray()) {
                    for (JsonNode n : node) {
                        if (n.isTextual()) list.add(n.asText().trim());
                    }
                } else if (node.isTextual()) {
                    list.add(node.asText().trim());
                }
                return list.isEmpty() ? null : list;
            }
            case "short":
            default: {
                String s = node.isTextual() ? node.asText().trim() : null;
                if (s == null || s.isBlank()) {
                    return null;
                }
                return s;
            }
        }
    }

    // ---------------- 文本预处理 ----------------

    /** 整体是 JSON 字符串（首尾为双引号）时解码一次；否则返回 null */
    private String decodeStringWrapper(String text) {
        if (text.length() >= 2 && text.startsWith("\"") && text.endsWith("\"")) {
            try {
                return objectMapper.readValue(text, String.class);
            } catch (Exception e) {
                return null;
            }
        }
        return null;
    }

    /** 反转义字面量 \n、\t、\r（模型把换行写成两个字符导致的非法 JSON） */
    private String unescapeWhitespace(String text) {
        return text
                .replace("\\r\\n", "\n")
                .replace("\\n", "\n")
                .replace("\\t", "\t");
    }

    private String stripCodeFence(String text) {
        String t = text.trim();
        int start = t.indexOf("```");
        if (start >= 0) {
            int after = t.indexOf('\n', start);
            if (after >= 0) {
                int end = t.lastIndexOf("```");
                if (end > after) {
                    return t.substring(after + 1, end).trim();
                }
            }
        }
        return t;
    }

    private String extractBlock(String text) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }
        int s2 = text.indexOf('[');
        int e2 = text.lastIndexOf(']');
        if (s2 >= 0 && e2 > s2) {
            return text.substring(s2, e2 + 1);
        }
        return text;
    }

    private String repairJson(String block) {
        StringBuilder sb = new StringBuilder();
        int braces = 0;
        int brackets = 0;
        boolean inString = false;
        boolean escaped = false;
        for (char c : block.toCharArray()) {
            sb.append(c);
            if (inString) {
                if (escaped) {
                    escaped = false;
                } else if (c == '\\') {
                    escaped = true;
                } else if (c == '"') {
                    inString = false;
                }
            } else if (c == '"') {
                inString = true;
            } else if (c == '{') {
                braces++;
            } else if (c == '}') {
                braces--;
            } else if (c == '[') {
                brackets++;
            } else if (c == ']') {
                brackets--;
            }
        }
        if (inString) {
            sb.append('"');
        }
        for (int i = 0; i < brackets; i++) {
            sb.append(']');
        }
        for (int i = 0; i < braces; i++) {
            sb.append('}');
        }
        // 去掉多余逗号：",}" 与 ",]"
        return sb.toString().replaceAll(",\\s*([}\\]])", "$1");
    }

    private ParseResult regexExtract(String text) {
        Matcher m = STEM_PATTERN.matcher(text);
        List<ParsedQuestion> list = new ArrayList<>();
        while (m.find()) {
            String stem = m.group(1)
                    .replace("\\n", "\n")
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\");
            if (stem.isBlank()) {
                continue;
            }
            ParsedQuestion q = new ParsedQuestion();
            q.setType("short");
            q.setStem(stem);
            q.setOptions(List.of());
            q.setAnswer("");
            q.setAnalysis("");
            q.setKnowledgePoints(List.of());
            list.add(q);
        }
        return list.isEmpty() ? null : new ParseResult(list, list.size(), 0, null);
    }

    private String text(JsonNode node, String field) {
        JsonNode n = node.get(field);
        return n != null && n.isTextual() ? n.asText() : null;
    }

    /**
     * 题型归一化：模型有时直接输出中文题型名（如"单选题"）或英文别名，
     * 统一映射为系统枚举 single/multiple/judge/fill/short；无法识别则返回 null（题目作废）。
     */
    private String normalizeType(String raw) {
        if (raw == null) {
            return null;
        }
        String t = raw.trim();
        String lower = t.toLowerCase(java.util.Locale.ROOT);
        if (VALID_TYPES.contains(lower)) {
            return lower;
        }
        if (t.contains("单选") || lower.contains("single") || lower.contains("choice")) {
            return "single";
        }
        if (t.contains("多选") || t.contains("不定项") || lower.contains("multiple")) {
            return "multiple";
        }
        if (t.contains("判断") || lower.contains("judge") || lower.contains("true/false")) {
            return "judge";
        }
        if (t.contains("填空") || lower.contains("fill") || lower.contains("blank")) {
            return "fill";
        }
        if (t.contains("简答") || t.contains("解答") || t.contains("问答") || t.contains("论述")
                || lower.contains("short") || lower.contains("essay")) {
            return "short";
        }
        return null;
    }
}

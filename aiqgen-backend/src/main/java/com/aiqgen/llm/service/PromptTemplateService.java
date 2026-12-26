package com.aiqgen.llm.service;

import com.aiqgen.common.context.LoginUser;
import com.aiqgen.common.context.SecurityUtils;
import com.aiqgen.common.enums.ErrorCode;
import com.aiqgen.common.exception.BizException;
import com.aiqgen.llm.dto.PromptTemplateUpsertRequest;
import com.aiqgen.llm.dto.PromptTemplateVO;
import com.aiqgen.llm.entity.PromptTemplate;
import com.aiqgen.llm.mapper.PromptTemplateMapper;
import com.aiqgen.llm.support.CallContext;
import com.aiqgen.llm.support.EffectiveLlmConfig;
import com.aiqgen.llm.support.LlmClient;
import com.aiqgen.llm.support.LlmResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 提示词模板服务：平台内置（只读）+ 空间自定义；生成时按"空间启用中 > 平台内置"取模板。
 */
@Service
@RequiredArgsConstructor
public class PromptTemplateService {

    /** 模板变量清单（与《02-功能模块设计》§5.2 一致） */
    public static final List<String> VARIABLES = List.of(
            "subject_name", "chapter_name", "knowledge_points", "question_type",
            "question_count", "difficulty", "score", "extra_requirements",
            "original_stem", "original_answer", "original_analysis");

    private final PromptTemplateMapper templateMapper;
    private final LlmClient llmClient;
    private final LlmConfigService llmConfigService;

    /** 列表：平台内置 + 本空间自定义 */
    public List<PromptTemplateVO> list(String type, String keyword) {
        LoginUser me = SecurityUtils.getCurrentUser();
        List<PromptTemplate> list = templateMapper.selectList(new LambdaQueryWrapper<PromptTemplate>()
                .and(w -> w.isNull(PromptTemplate::getTeamId).or().eq(PromptTemplate::getTeamId, me.getTeamId()))
                .eq(StringUtils.hasText(type), PromptTemplate::getType, type)
                .like(StringUtils.hasText(keyword), PromptTemplate::getName, keyword)
                .orderByAsc(PromptTemplate::getType)
                .orderByDesc(PromptTemplate::getBuiltin)
                .orderByAsc(PromptTemplate::getId));
        return PromptTemplateVO.from(list);
    }

    public PromptTemplateVO create(PromptTemplateUpsertRequest req) {
        LoginUser me = SecurityUtils.getCurrentUser();
        PromptTemplate t = new PromptTemplate();
        t.setTeamId(me.getTeamId());
        t.setType(req.getType());
        t.setName(req.getName());
        t.setSystemPrompt(req.getSystemPrompt());
        t.setUserPrompt(req.getUserPrompt());
        t.setDescription(req.getDescription());
        t.setBuiltin(0);
        t.setEnabled(Boolean.TRUE.equals(req.getEnabled()) ? 1 : 0);
        templateMapper.insert(t);
        return PromptTemplateVO.from(t);
    }

    public void update(Long id, PromptTemplateUpsertRequest req) {
        PromptTemplate t = mustOwnTemplate(id);
        PromptTemplate update = new PromptTemplate();
        update.setId(t.getId());
        update.setType(req.getType());
        update.setName(req.getName());
        update.setSystemPrompt(req.getSystemPrompt());
        update.setUserPrompt(req.getUserPrompt());
        update.setDescription(req.getDescription());
        update.setEnabled(Boolean.TRUE.equals(req.getEnabled()) ? 1 : 0);
        templateMapper.updateById(update);
    }

    public void updateStatus(Long id, boolean enabled) {
        PromptTemplate t = mustOwnTemplate(id);
        PromptTemplate update = new PromptTemplate();
        update.setId(t.getId());
        update.setEnabled(enabled ? 1 : 0);
        templateMapper.updateById(update);
    }

    public void delete(Long id) {
        PromptTemplate t = mustOwnTemplate(id);
        templateMapper.deleteById(t.getId());
    }

    /** 试运行：渲染模板并真实调用一次（计入配额与日志） */
    public String test(Long templateId, Map<String, String> variables) {
        LoginUser me = SecurityUtils.getCurrentUser();
        PromptTemplate t = templateMapper.selectById(templateId);
        if (t == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "模板不存在");
        }
        llmConfigService.checkQuota(me.getTeamId());
        EffectiveLlmConfig config = llmConfigService.getEffective(me.getTeamId());
        LlmResult result = llmClient.chat(
                CallContext.builder()
                        .teamId(me.getTeamId())
                        .userId(me.getUserId())
                        .businessType("template-test")
                        .templateId(t.getId())
                        .questionCount(1)
                        .questionType(t.getType())
                        .build(),
                render(t.getSystemPrompt(), variables),
                render(t.getUserPrompt(), variables),
                config);
        return result.getContent();
    }

    /** 变量清单与说明 */
    public List<Map<String, String>> variables() {
        Map<String, String> desc = new LinkedHashMap<>();
        desc.put("subject_name", "学科名");
        desc.put("chapter_name", "章节名（可空）");
        desc.put("knowledge_points", "知识点列表（顿号分隔）");
        desc.put("question_type", "题型中文名");
        desc.put("question_count", "生成数量");
        desc.put("difficulty", "难度（容易/中等/困难）");
        desc.put("score", "每题分值");
        desc.put("extra_requirements", "附加要求（可空）");
        desc.put("original_stem", "原题题干（变式）");
        desc.put("original_answer", "原题答案（变式）");
        desc.put("original_analysis", "原题解析（变式）");
        List<Map<String, String>> result = new java.util.ArrayList<>();
        desc.forEach((k, v) -> {
            Map<String, String> item = new LinkedHashMap<>();
            item.put("name", k);
            item.put("description", v);
            result.add(item);
        });
        return result;
    }

    /** 取启用中的模板：空间自定义优先，否则平台内置 */
    public PromptTemplate getEnabled(String type, Long teamId) {
        PromptTemplate space = templateMapper.selectOne(new LambdaQueryWrapper<PromptTemplate>()
                .eq(PromptTemplate::getTeamId, teamId)
                .eq(PromptTemplate::getType, type)
                .eq(PromptTemplate::getEnabled, 1)
                .last("LIMIT 1"));
        if (space != null) {
            return space;
        }
        return templateMapper.selectOne(new LambdaQueryWrapper<PromptTemplate>()
                .isNull(PromptTemplate::getTeamId)
                .eq(PromptTemplate::getType, type)
                .eq(PromptTemplate::getEnabled, 1)
                .last("LIMIT 1"));
    }

    /** 变量渲染：{{key}} → 值 */
    public String render(String template, Map<String, String> variables) {
        if (template == null) {
            return "";
        }
        String result = template;
        for (Map.Entry<String, String> e : variables.entrySet()) {
            result = result.replace("{{" + e.getKey() + "}}", e.getValue() == null ? "" : e.getValue());
        }
        return result;
    }

    private PromptTemplate mustOwnTemplate(Long id) {
        PromptTemplate t = templateMapper.selectById(id);
        if (t == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "模板不存在");
        }
        LoginUser me = SecurityUtils.getCurrentUser();
        if (t.getTeamId() == null || !t.getTeamId().equals(me.getTeamId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "平台内置模板为只读，仅可修改自己空间创建的模板");
        }
        return t;
    }
}

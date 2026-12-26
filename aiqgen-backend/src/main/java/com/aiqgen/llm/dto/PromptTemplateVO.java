package com.aiqgen.llm.dto;

import com.aiqgen.llm.entity.PromptTemplate;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 提示词模板视图
 */
@Data
public class PromptTemplateVO {

    private Long id;
    private String type;
    private String name;
    private String systemPrompt;
    private String userPrompt;
    private String variablesJson;
    private String description;
    private Integer builtin;
    private Integer enabled;
    /** platform 平台内置（只读）/ private 空间自定义 */
    private String scope;
    private LocalDateTime updatedAt;

    public static PromptTemplateVO from(PromptTemplate t) {
        PromptTemplateVO vo = new PromptTemplateVO();
        vo.id = t.getId();
        vo.type = t.getType();
        vo.name = t.getName();
        vo.systemPrompt = t.getSystemPrompt();
        vo.userPrompt = t.getUserPrompt();
        vo.variablesJson = t.getVariablesJson();
        vo.description = t.getDescription();
        vo.builtin = t.getBuiltin();
        vo.enabled = t.getEnabled();
        vo.scope = t.getTeamId() == null ? "platform" : "private";
        vo.updatedAt = t.getUpdatedAt();
        return vo;
    }

    public static List<PromptTemplateVO> from(List<PromptTemplate> list) {
        List<PromptTemplateVO> result = new ArrayList<>();
        for (PromptTemplate t : list) {
            result.add(from(t));
        }
        return result;
    }
}

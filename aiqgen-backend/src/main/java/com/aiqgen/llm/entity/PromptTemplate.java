package com.aiqgen.llm.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 提示词模板（team_id NULL = 平台内置，builtin=1 不可删除）
 */
@Data
@TableName("prompt_template")
public class PromptTemplate {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long teamId;

    /** single/multiple/judge/fill/short/variant */
    private String type;

    private String name;

    private String systemPrompt;

    private String userPrompt;

    private String variablesJson;

    private String description;

    private Integer builtin;

    private Integer enabled;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}

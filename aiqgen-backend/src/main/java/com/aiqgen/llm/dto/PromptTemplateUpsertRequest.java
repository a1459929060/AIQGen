package com.aiqgen.llm.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 提示词模板新增/修改请求
 */
@Data
public class PromptTemplateUpsertRequest {

    @NotBlank(message = "题型不能为空")
    @Pattern(regexp = "single|multiple|judge|fill|short|variant", message = "题型取值不合法")
    private String type;

    @NotBlank(message = "模板名称不能为空")
    @Size(max = 100, message = "模板名称不能超过 100 字")
    private String name;

    @NotBlank(message = "系统提示词不能为空")
    private String systemPrompt;

    @NotBlank(message = "用户提示词不能为空")
    private String userPrompt;

    @Size(max = 500, message = "说明不能超过 500 字")
    private String description;

    private Boolean enabled = true;
}

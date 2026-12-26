package com.aiqgen.question.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 题目选项项
 */
@Data
public class QuestionOptionDTO {

    @NotBlank(message = "选项标识不能为空")
    private String key;

    @NotBlank(message = "选项内容不能为空")
    private String text;
}

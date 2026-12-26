package com.aiqgen.generate.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 变式出题请求（基于题库原题生成同考点、不同情境的题目）
 */
@Data
public class VariantRequest {

    @NotNull(message = "原题不能为空")
    private Long questionId;

    @Min(value = 1, message = "变式数量范围 1~5")
    @Max(value = 5, message = "变式数量范围 1~5")
    private Integer count = 2;

    /** 可选：调整变式题难度；不传则沿用原题难度 */
    @Pattern(regexp = "easy|medium|hard", message = "难度取值不合法")
    private String difficulty;

    /** 可选：情境/风格要求 */
    @Size(max = 200, message = "情境要求不能超过 200 字")
    private String requirement;
}

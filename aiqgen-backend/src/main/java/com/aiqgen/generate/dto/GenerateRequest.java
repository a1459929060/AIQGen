package com.aiqgen.generate.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * AI 试题生成请求（约束规范 §6 生成参数结构）
 */
@Data
public class GenerateRequest {

    @NotNull(message = "学科不能为空")
    private Long subjectId;

    private Long chapterId;

    @NotEmpty(message = "至少选择一个知识点")
    @Size(max = 5, message = "知识点最多选择 5 个")
    private List<Long> knowledgePointIds;

    @NotBlank(message = "题型不能为空")
    @Pattern(regexp = "single|multiple|judge|fill|short", message = "题型取值不合法")
    private String questionType;

    @Min(value = 1, message = "题目数量范围 1~10")
    @Max(value = 10, message = "题目数量范围 1~10")
    private Integer questionCount = 5;

    @NotBlank(message = "难度不能为空")
    @Pattern(regexp = "easy|medium|hard", message = "难度取值不合法")
    private String difficulty;

    @NotNull(message = "分值不能为空")
    @DecimalMin(value = "0.5", message = "分值最小 0.5")
    private BigDecimal score;

    @Size(max = 500, message = "附加要求不能超过 500 字")
    private String extraRequirements;
}

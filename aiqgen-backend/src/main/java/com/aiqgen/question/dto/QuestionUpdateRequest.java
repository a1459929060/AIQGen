package com.aiqgen.question.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 试题修改请求（教师校对 / 管理员代改；学科与题型不可变）
 */
@Data
public class QuestionUpdateRequest {

    @NotBlank(message = "题干不能为空")
    private String stem;

    private List<QuestionOptionDTO> options;

    @NotNull(message = "答案不能为空")
    private Object answer;

    private String analysis;

    @NotBlank(message = "难度不能为空")
    @Pattern(regexp = "easy|medium|hard", message = "难度取值不合法")
    private String difficulty;

    @NotNull(message = "分值不能为空")
    @DecimalMin(value = "0.5", message = "分值最小 0.5")
    private BigDecimal score;

    /** 知识点 id 列表（1~5 个，必须属于题目所在学科） */
    @Size(max = 5, message = "知识点最多选择 5 个")
    private List<Long> knowledgePointIds;
}

package com.aiqgen.paper.dto;

import jakarta.validation.Valid;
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
import java.util.Map;

/**
 * 条件自动组卷请求
 */
@Data
public class AutoPaperRequest {

    @NotBlank(message = "试卷标题不能为空")
    @Size(max = 200, message = "试卷标题不能超过 200 字")
    private String title;

    @Size(max = 500, message = "试卷说明不能超过 500 字")
    private String description;

    @NotNull(message = "学科不能为空")
    private Long subjectId;

    private Long chapterId;

    @Size(max = 5, message = "知识点最多选择 5 个")
    private List<Long> knowledgePointIds;

    @NotEmpty(message = "请至少配置一个题型板块")
    @Valid
    private List<Section> sections;

    /**
     * 难度比例（百分比）：{"easy":30,"medium":50,"hard":20}
     * 为空则默认 30/50/20；三者之和必须为 100
     */
    private Map<String, Integer> difficultyRatio;

    @Data
    public static class Section {

        @NotBlank(message = "题型不能为空")
        @Pattern(regexp = "single|multiple|judge|fill|short", message = "题型取值不合法")
        private String type;

        @NotNull(message = "题目数量不能为空")
        @Min(value = 1, message = "每个题型至少 1 题")
        @Max(value = 50, message = "每个题型最多 50 题")
        private Integer count;

        @NotNull(message = "每题分值不能为空")
        @DecimalMin(value = "0.5", message = "每题分值最小 0.5")
        private BigDecimal score;
    }
}

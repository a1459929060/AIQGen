package com.aiqgen.paper.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 试卷题目视图（来自试卷快照，与题库解耦）
 */
@Data
public class PaperQuestionVO {

    /** 试卷题目行 id（paper_question.id） */
    private Long id;

    private Long questionId;
    private Integer sort;
    private BigDecimal score;

    private String type;
    private String difficulty;
    private String stem;
    private java.util.List<java.util.Map<String, String>> options;
    private Object answer;
    private String analysis;
    private java.util.List<String> knowledgePointNames;
}

package com.aiqgen.question.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 试题视图（列表与详情共用）
 */
@Data
public class QuestionVO {

    private Long id;
    private Long subjectId;
    private String subjectName;
    private Long chapterId;
    private String chapterName;

    private String type;
    private String difficulty;
    private BigDecimal score;

    private String stem;
    /** [{key,text}]（单选/多选） */
    private List<Map<String, String>> options;
    /** single/judge/short → String；multiple/fill → List<String> */
    private Object answer;
    private String analysis;

    /** ai / manual / variant */
    private String source;
    private Long sourceQuestionId;

    /** pending / approved / rejected */
    private String status;
    /** 0 下架 / 1 上架 */
    private Integer onShelf;

    private Long creatorId;
    private String creatorName;
    private Long reviewerId;
    private LocalDateTime reviewedAt;
    private String rejectReason;

    private List<Long> knowledgePointIds;
    private List<String> knowledgePointNames;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

package com.aiqgen.generate.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 生成记录详情（含当时生成/编辑后的草稿题）
 */
@Data
public class RecordDetailVO {

    private Long id;
    private String businessType;
    private Long subjectId;
    private Integer questionCount;
    private Integer successCount;
    private String status;
    private String errorMsg;
    private Integer durationMs;
    private String model;
    private LocalDateTime createdAt;
    private List<DraftQuestionDTO> questions = List.of();
}

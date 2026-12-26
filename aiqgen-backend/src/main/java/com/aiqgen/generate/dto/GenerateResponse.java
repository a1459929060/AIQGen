package com.aiqgen.generate.dto;

import lombok.Data;

import java.util.List;

/**
 * 生成响应：successCount/failCount 必须如实返回（约束规范 §6）
 */
@Data
public class GenerateResponse {

    private Long recordId;
    private Integer successCount;
    private Integer failCount;
    private String model;
    private Integer durationMs;
    private String errorMsg;
    private List<DraftQuestionDTO> questions = List.of();
}

package com.aiqgen.llm.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 大模型调用日志（列表项，不含大字段内容）
 */
@Data
public class LlmCallLogVO {

    private Long id;
    private String businessType;
    private String model;
    private Integer promptTokens;
    private Integer completionTokens;
    private Integer durationMs;
    private String status;
    private String errorMsg;
    private Long userId;
    private String creatorName;
    private LocalDateTime createdAt;
}

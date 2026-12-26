package com.aiqgen.llm.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * LLM 配置视图（apiKey 只返回掩码，约束规范 §6）
 */
@Data
public class LlmConfigVO {

    private String baseUrl;
    private String apiKeyMasked;
    private String model;
    private BigDecimal temperature;
    private Integer maxTokens;
    private Integer timeoutMs;
    private Integer dailyQuota;
    private Boolean enabled;
    /** 当前生效来源：platform 平台默认 / space 本空间配置 */
    private String scope;
    private String message;
}

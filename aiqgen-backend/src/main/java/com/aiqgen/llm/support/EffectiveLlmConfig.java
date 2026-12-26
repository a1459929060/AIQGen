package com.aiqgen.llm.support;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 生效配置（apiKey 已解密），供 LlmClient 使用
 */
@Data
@AllArgsConstructor
public class EffectiveLlmConfig {

    private String baseUrl;
    /** 已解密的明文 key，仅内存使用，绝不返回前端/落日志 */
    private String apiKey;
    private String model;
    private BigDecimal temperature;
    private Integer maxTokens;
    private Integer timeoutMs;
    private Integer dailyQuota;
}

package com.aiqgen.llm.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

/**
 * LLM 配置保存请求（apiKey 为空表示沿用现有值）
 */
@Data
public class LlmConfigUpdateRequest {

    @NotBlank(message = "接口地址不能为空")
    private String baseUrl;

    /** 留空 = 不修改 */
    private String apiKey;

    @NotBlank(message = "模型名不能为空")
    private String model;

    @DecimalMin(value = "0", message = "temperature 范围 0~2")
    @DecimalMax(value = "2", message = "temperature 范围 0~2")
    private BigDecimal temperature = new BigDecimal("0.70");

    @Min(value = 256, message = "maxTokens 最小 256")
    @Max(value = 8192, message = "maxTokens 最大 8192")
    private Integer maxTokens = 4096;

    @Min(value = 5000, message = "超时最小 5 秒")
    @Max(value = 300000, message = "超时最大 300 秒")
    private Integer timeoutMs = 60000;

    @Min(value = 1, message = "每日配额最小 1")
    private Integer dailyQuota = 500;

    private Boolean enabled = true;
}

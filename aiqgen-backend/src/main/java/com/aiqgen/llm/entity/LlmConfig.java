package com.aiqgen.llm.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 大模型接口配置（team_id NULL = 平台默认；生效优先级：空间配置 > 平台默认）
 */
@Data
@TableName("llm_config")
public class LlmConfig {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long teamId;

    private String baseUrl;

    /** AES 加密存储（enc: 前缀），接口只返回掩码 */
    private String apiKey;

    private String model;

    private BigDecimal temperature;

    private Integer maxTokens;

    private Integer timeoutMs;

    private Integer dailyQuota;

    private Integer enabled;

    private LocalDateTime updatedAt;
}

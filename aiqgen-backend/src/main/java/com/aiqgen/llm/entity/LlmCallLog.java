package com.aiqgen.llm.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 大模型调用日志
 */
@Data
@TableName("llm_call_log")
public class LlmCallLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long teamId;

    private Long userId;

    private String businessType;

    private Long templateId;

    private String requestContent;

    private String responseContent;

    private String model;

    private Integer promptTokens;

    private Integer completionTokens;

    private Integer durationMs;

    private String status;

    private String errorMsg;

    private LocalDateTime createdAt;
}

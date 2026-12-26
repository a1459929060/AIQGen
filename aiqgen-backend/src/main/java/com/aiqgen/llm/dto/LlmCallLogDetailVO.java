package com.aiqgen.llm.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 大模型调用日志详情（含请求/响应原文）
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class LlmCallLogDetailVO extends LlmCallLogVO {

    private String requestContent;
    private String responseContent;
}

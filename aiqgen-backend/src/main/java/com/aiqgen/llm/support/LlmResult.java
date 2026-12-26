package com.aiqgen.llm.support;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * LLM 调用结果
 */
@Data
@AllArgsConstructor
public class LlmResult {

    private String content;
    private String model;
    private Integer promptTokens;
    private Integer completionTokens;
    private Integer durationMs;
}

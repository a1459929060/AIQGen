package com.aiqgen.llm.support;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

/**
 * 单次 LLM 调用的上下文（用于落 llm_call_log 与 Mock 生成）
 */
@Data
@Builder
@AllArgsConstructor
public class CallContext {

    private Long teamId;
    private Long userId;
    /** generate/regenerate/variant/template-test/test */
    private String businessType;
    private Long templateId;
    private Integer questionCount;
    private String questionType;

    /** 是否要求 JSON 输出（发送 response_format=json_object；DeepSeek 要求提示词含 json 字样，连通测试为 false） */
    @Builder.Default
    private boolean jsonMode = true;
}

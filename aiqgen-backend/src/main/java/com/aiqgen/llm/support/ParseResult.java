package com.aiqgen.llm.support;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

/**
 * 解析结果（successCount + failCount 必须如实返回给前端，约束规范 §6）
 */
@Data
@AllArgsConstructor
public class ParseResult {

    private List<ParsedQuestion> questions;
    private int successCount;
    private int failCount;
    private String error;

    public static ParseResult fail(int requestedCount, String error) {
        return new ParseResult(List.of(), 0, requestedCount, error);
    }
}

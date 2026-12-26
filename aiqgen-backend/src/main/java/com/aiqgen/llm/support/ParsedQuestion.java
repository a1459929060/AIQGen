package com.aiqgen.llm.support;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

/**
 * 解析后的题目（未落库的中间结构）
 */
@Data
public class ParsedQuestion {

    private String type;
    private String stem;
    private List<Option> options = List.of();
    /** single/judge/short → String；multiple/fill → List<String> */
    private Object answer;
    private String analysis;
    private List<String> knowledgePoints = List.of();

    @Data
    @AllArgsConstructor
    public static class Option {
        private String key;
        private String text;
    }
}

package com.aiqgen.generate.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 草稿题 DTO（生成结果/保存/编辑共用；answer：single/judge/short 为字符串，multiple/fill 为数组）
 */
@Data
public class DraftQuestionDTO {

    private Long id;
    private Integer seqNo;
    private String type;
    private String stem;
    private List<OptionDTO> options = List.of();
    private Object answer;
    private String analysis;
    private String difficulty;
    private BigDecimal score;
    private List<Long> knowledgePointIds = List.of();

    @Data
    @AllArgsConstructor
    public static class OptionDTO {
        private String key;
        private String text;
    }
}

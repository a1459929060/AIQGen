package com.aiqgen.paper.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 试卷详情（含题目）
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PaperDetailVO extends PaperVO {

    private List<PaperQuestionVO> questions = List.of();
}

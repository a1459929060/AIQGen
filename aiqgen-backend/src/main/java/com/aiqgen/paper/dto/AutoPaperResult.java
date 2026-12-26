package com.aiqgen.paper.dto;

import lombok.Data;

import java.util.List;

/**
 * 自动组卷结果：试卷 + 约束满足情况说明（题池不足/难度借用等）
 */
@Data
public class AutoPaperResult {

    private PaperDetailVO paper;
    private List<String> notes;
}

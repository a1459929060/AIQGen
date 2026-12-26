package com.aiqgen.paper.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 试卷题目（P4 仅用于"题目被试卷引用禁止删除"校验，完整组卷在 P5 使用）
 */
@Data
@TableName("paper_question")
public class PaperQuestion {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long paperId;

    private Long questionId;

    private Integer sort;

    private BigDecimal score;

    private String snapshot;

    private LocalDateTime createdAt;
}

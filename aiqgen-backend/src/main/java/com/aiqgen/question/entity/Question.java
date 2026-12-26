package com.aiqgen.question.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 正式题库试题（P3 先用于草稿提交入库）
 */
@Data
@TableName("question")
public class Question {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long teamId;

    private Long subjectId;

    private Long chapterId;

    private String type;

    private String difficulty;

    private BigDecimal score;

    private String stem;

    /** 选项 JSON 文本 */
    private String options;

    private String answer;

    private String analysis;

    /** ai/manual/variant */
    private String source;

    private Long sourceQuestionId;

    /** pending/approved/rejected */
    private String status;

    private Integer onShelf;

    private Long creatorId;

    private Long reviewerId;

    private LocalDateTime reviewedAt;

    private String rejectReason;

    @TableLogic
    private Integer deleted;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}

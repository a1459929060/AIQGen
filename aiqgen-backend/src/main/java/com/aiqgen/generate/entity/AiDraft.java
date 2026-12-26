package com.aiqgen.generate.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * AI 生成草稿题（未入正式题库）
 */
@Data
@TableName("ai_draft")
public class AiDraft {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long teamId;

    /** 所属生成记录（批次）id */
    private Long recordId;

    private Long userId;

    private Integer seqNo;

    private Long subjectId;

    private Long chapterId;

    private String type;

    private String difficulty;

    private BigDecimal score;

    private String stem;

    /** 选项 JSON 文本 */
    private String options;

    /** 答案：single/judge/short 为纯文本；multiple/fill 为 JSON 数组文本 */
    private String answer;

    private String analysis;

    /** 知识点 id JSON 数组文本 */
    private String knowledgePointIds;

    /** editing/submitted/discarded */
    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}

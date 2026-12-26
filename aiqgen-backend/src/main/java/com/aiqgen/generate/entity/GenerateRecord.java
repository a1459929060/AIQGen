package com.aiqgen.generate.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 生成/变式调用记录（一次生成对应一批 ai_draft）
 */
@Data
@TableName("generate_record")
public class GenerateRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long teamId;

    private Long userId;

    /** generate/regenerate/variant/template-test */
    private String businessType;

    private Long subjectId;

    private String paramsJson;

    private String promptContent;

    private String responseContent;

    private Integer questionCount;

    private Integer successCount;

    /** success/partial/fail */
    private String status;

    private String errorMsg;

    private Integer durationMs;

    private String model;

    private LocalDateTime createdAt;
}

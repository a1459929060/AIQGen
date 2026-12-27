package com.aiqgen.subject.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识点（冗余 subject_id 便于按学科检索；team_id 为空 = 平台公共只读，非空 = 所属空间私有）
 */
@Data
@TableName("knowledge_point")
public class KnowledgePoint {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long teamId;

    private Long chapterId;

    private Long subjectId;

    private String name;

    private String description;

    private Integer sort;

    private LocalDateTime createdAt;
}

package com.aiqgen.subject.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 章节（归属学科；team_id 为空 = 平台公共只读，非空 = 所属空间私有）
 */
@Data
@TableName("chapter")
public class Chapter {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long teamId;

    private Long subjectId;

    private String name;

    private Integer sort;

    private LocalDateTime createdAt;
}

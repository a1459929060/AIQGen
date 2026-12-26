package com.aiqgen.subject.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 学科（team_id NULL = 平台公共分类，所有空间只读）
 */
@Data
@TableName("subject")
public class Subject {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 空间 id，NULL=平台公共分类 */
    private Long teamId;

    private String name;

    private String code;

    private Integer sort;

    /** 0 停用 / 1 启用 */
    private Integer enabled;

    private LocalDateTime createdAt;
}

package com.aiqgen.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 使用空间（个人/团队），多租户根
 */
@Data
@TableName("team")
public class Team {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    /** 团队邀请码（8 位，个人空间也生成但不使用） */
    private String code;

    /** personal 个人 / team 团队 */
    private String type;

    /** 创建者（空间管理员）用户 id */
    private Long ownerId;

    /** active 正常 / frozen 冻结 */
    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}

package com.aiqgen.auth.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户（个人用户/团队管理员/教师）
 */
@Data
@TableName("sys_user")
public class SysUser {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属空间 id（多租户） */
    private Long teamId;

    private String username;

    /** BCrypt 密文 */
    private String password;

    private String realName;

    private String email;

    private String phone;

    /** admin（团队管理员/个人用户）/ teacher（教师） */
    private String role;

    /** pending 待审核 / active 启用 / disabled 禁用 */
    private String status;

    private String wxOpenid;

    private String wxUnionid;

    private LocalDateTime lastLoginAt;

    @TableLogic
    private Integer deleted;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}

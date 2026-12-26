package com.aiqgen.auth.dto;

import com.aiqgen.auth.entity.SysUser;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户视图（不含密码）
 */
@Data
public class UserVO {

    private Long id;
    private Long teamId;
    private String username;
    private String realName;
    private String email;
    private String phone;
    private String role;
    private String status;
    private LocalDateTime lastLoginAt;
    private LocalDateTime createdAt;

    public static UserVO from(SysUser u) {
        UserVO vo = new UserVO();
        vo.id = u.getId();
        vo.teamId = u.getTeamId();
        vo.username = u.getUsername();
        vo.realName = u.getRealName();
        vo.email = u.getEmail();
        vo.phone = u.getPhone();
        vo.role = u.getRole();
        vo.status = u.getStatus();
        vo.lastLoginAt = u.getLastLoginAt();
        vo.createdAt = u.getCreatedAt();
        return vo;
    }
}

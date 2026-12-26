package com.aiqgen.common.context;

import lombok.Data;

/**
 * 当前登录用户（JWT 载荷），作为 SecurityContext 的 principal
 */
@Data
public class LoginUser {

    private Long userId;
    private String username;
    /** admin（团队管理员/个人用户）/ teacher（教师） */
    private String role;
    /** 所属空间 id（多租户） */
    private Long teamId;
}

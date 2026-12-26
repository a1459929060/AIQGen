package com.aiqgen.auth.dto;

import lombok.Data;

/**
 * 登录/注册响应：token + 用户信息 + 空间信息
 */
@Data
public class LoginResponse {

    private String token;
    private UserVO user;
    private TeamVO team;

    public static LoginResponse of(String token, UserVO user, TeamVO team) {
        LoginResponse r = new LoginResponse();
        r.token = token;
        r.user = user;
        r.team = team;
        return r;
    }
}

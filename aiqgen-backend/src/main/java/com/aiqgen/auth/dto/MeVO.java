package com.aiqgen.auth.dto;

import lombok.Data;

/**
 * 当前登录信息（/auth/me 响应）
 */
@Data
public class MeVO {

    private UserVO user;
    private TeamVO team;
}

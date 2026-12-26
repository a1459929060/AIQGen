package com.aiqgen.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 注册请求（三入口：personal 个人 / create-team 创建团队 / join-team 邀请码加入）
 */
@Data
public class RegisterRequest {

    @NotBlank(message = "注册方式不能为空")
    @Pattern(regexp = "personal|create-team|join-team", message = "注册方式不合法")
    private String registerType;

    @NotBlank(message = "用户名不能为空")
    @Pattern(regexp = "^[a-zA-Z0-9_]{4,20}$", message = "用户名需为 4-20 位字母、数字或下划线")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d)[\\S]{8,20}$", message = "密码需 8-20 位且同时包含字母和数字")
    private String password;

    @NotBlank(message = "真实姓名不能为空")
    private String realName;

    @Email(message = "邮箱格式不正确")
    private String email;

    private String phone;

    /** create-team 时必填 */
    private String teamName;

    /** join-team 时必填 */
    private String inviteCode;
}

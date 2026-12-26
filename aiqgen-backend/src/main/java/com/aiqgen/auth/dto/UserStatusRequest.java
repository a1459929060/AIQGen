package com.aiqgen.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 修改成员状态请求（审核/启用/禁用）
 */
@Data
public class UserStatusRequest {

    @NotBlank(message = "状态不能为空")
    @Pattern(regexp = "active|disabled", message = "状态取值仅支持 active 或 disabled")
    private String status;
}

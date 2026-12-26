package com.aiqgen.auth.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 修改团队信息请求
 */
@Data
public class TeamUpdateRequest {

    @NotBlank(message = "团队名称不能为空")
    private String name;
}

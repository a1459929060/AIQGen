package com.aiqgen.generate.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 单题重新生成请求
 */
@Data
public class RegenerateRequest {

    @Size(max = 200, message = "重生成原因不能超过 200 字")
    private String reason;
}

package com.aiqgen.paper.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/**
 * 试卷状态请求（draft / published）
 */
@Data
public class PaperStatusRequest {

    @NotBlank(message = "状态不能为空")
    @Pattern(regexp = "draft|published", message = "状态仅支持 draft 或 published")
    private String status;
}

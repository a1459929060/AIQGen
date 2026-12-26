package com.aiqgen.question.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 试题审核请求
 */
@Data
public class ReviewRequest {

    @NotBlank(message = "审核结论不能为空")
    @Pattern(regexp = "approve|reject", message = "审核结论仅支持 approve / reject")
    private String decision;

    /** 驳回原因（reject 时必填） */
    @Size(max = 500, message = "驳回原因不能超过 500 字")
    private String reason;
}

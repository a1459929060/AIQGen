package com.aiqgen.subject.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 学科新增/修改请求
 */
@Data
public class SubjectUpsertRequest {

    @NotBlank(message = "学科名称不能为空")
    @Size(max = 50, message = "学科名称不能超过 50 字")
    private String name;

    @Size(max = 20, message = "学科编码不能超过 20 字")
    private String code;

    private Integer sort = 0;

    private Boolean enabled = true;
}

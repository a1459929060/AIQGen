package com.aiqgen.subject.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 章节新增/修改请求
 */
@Data
public class ChapterUpsertRequest {

    @NotNull(message = "所属学科不能为空")
    private Long subjectId;

    @NotBlank(message = "章节名称不能为空")
    @Size(max = 100, message = "章节名称不能超过 100 字")
    private String name;

    private Integer sort = 0;
}

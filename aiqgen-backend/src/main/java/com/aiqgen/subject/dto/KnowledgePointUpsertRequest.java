package com.aiqgen.subject.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 知识点新增/修改请求
 */
@Data
public class KnowledgePointUpsertRequest {

    @NotNull(message = "所属章节不能为空")
    private Long chapterId;

    @NotBlank(message = "知识点名称不能为空")
    @Size(max = 100, message = "知识点名称不能超过 100 字")
    private String name;

    @Size(max = 500, message = "知识点说明不能超过 500 字")
    private String description;

    private Integer sort = 0;
}

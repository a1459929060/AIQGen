package com.aiqgen.paper.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 手动组卷请求
 */
@Data
public class PaperCreateRequest {

    @NotBlank(message = "试卷标题不能为空")
    @Size(max = 200, message = "试卷标题不能超过 200 字")
    private String title;

    @Size(max = 500, message = "试卷说明不能超过 500 字")
    private String description;

    @NotEmpty(message = "请至少选择一道题目")
    private List<Long> questionIds;
}

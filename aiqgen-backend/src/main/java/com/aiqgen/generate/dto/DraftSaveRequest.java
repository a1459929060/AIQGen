package com.aiqgen.generate.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * 草稿批量保存请求
 */
@Data
public class DraftSaveRequest {

    @NotEmpty(message = "题目列表不能为空")
    private List<DraftQuestionDTO> questions;
}

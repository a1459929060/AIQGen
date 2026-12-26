package com.aiqgen.generate.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 草稿提交审核请求（按批次内序号勾选）
 */
@Data
public class SubmitRequest {

    @NotNull(message = "生成记录不能为空")
    private Long recordId;

    @NotEmpty(message = "至少勾选一道题目")
    private List<Integer> seqNos;
}

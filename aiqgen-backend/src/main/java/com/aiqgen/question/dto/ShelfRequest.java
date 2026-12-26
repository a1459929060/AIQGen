package com.aiqgen.question.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 上下架请求
 */
@Data
public class ShelfRequest {

    @NotNull(message = "上下架状态不能为空")
    private Boolean onShelf;
}

package com.aiqgen.paper.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 试卷修改请求（标题/说明 + 题目顺序与分值调整）
 */
@Data
public class PaperUpdateRequest {

    @Size(max = 200, message = "试卷标题不能超过 200 字")
    private String title;

    @Size(max = 500, message = "试卷说明不能超过 500 字")
    private String description;

    /** items 顺序即题目新顺序；必须与试卷现有题目集合一致 */
    @Valid
    private List<Item> items;

    @Data
    public static class Item {

        @NotNull(message = "题目不能为空")
        private Long questionId;

        @NotNull(message = "分值不能为空")
        @DecimalMin(value = "0.5", message = "分值最小 0.5")
        private BigDecimal score;
    }
}

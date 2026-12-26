package com.aiqgen.stat.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 名称 + 计数（分类分布数据点）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NameCount {

    private String name;
    private int count;
}

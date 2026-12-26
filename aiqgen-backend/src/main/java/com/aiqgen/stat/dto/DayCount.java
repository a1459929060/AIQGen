package com.aiqgen.stat.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 按天计数（近 N 天趋势图数据点）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DayCount {

    /** MM-dd */
    private String date;
    private int count;
}

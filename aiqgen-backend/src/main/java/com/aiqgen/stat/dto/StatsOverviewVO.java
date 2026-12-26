package com.aiqgen.stat.dto;

import lombok.Data;

import java.util.List;

/**
 * 教师（个人）统计看板数据
 */
@Data
public class StatsOverviewVO {

    // 我的题目
    private int questionTotal;
    private int questionApproved;
    private int questionPending;
    private int questionRejected;
    private int questionOnShelf;

    // 我的试卷
    private int paperTotal;
    private int paperDraft;
    private int paperPublished;

    // 我的生成记录
    private int genTotal;
    private int genSuccess;
    private int genPartial;
    private int genFail;
    private int genTotalQuestions;
    private int genToday;
    private double genSuccessRate;
    private long genAvgDurationMs;

    // 近 7 天生成次数
    private List<DayCount> recentDays;
}

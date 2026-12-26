package com.aiqgen.stat.dto;

import lombok.Data;

import java.util.List;

/**
 * 管理端（团队）统计看板数据
 */
@Data
public class AdminStatsVO {

    // 用户
    private int userTotal;
    private int userActive;
    private int userPending;
    private int userDisabled;

    // 题目
    private int questionTotal;
    private int questionApproved;
    private int questionPending;
    private int questionRejected;

    // 试卷
    private int paperTotal;
    private int paperDraft;
    private int paperPublished;

    // 生成记录
    private int genTotal;
    private int genSuccess;
    private double genSuccessRate;
    private long genAvgDurationMs;

    // LLM 调用与配额
    private int llmTodayCalls;
    private int llmTotalCalls;
    private long llmTotalTokens;
    private long llmAvgDurationMs;
    private int llmQuota;
    private int llmQuotaUsed;

    // 题目学科分布 / 近 7 天调用趋势
    private List<NameCount> subjectDist;
    private List<DayCount> callTrend;
}

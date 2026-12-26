package com.aiqgen.stat.controller;

import com.aiqgen.common.result.Result;
import com.aiqgen.stat.dto.StatsOverviewVO;
import com.aiqgen.stat.service.StatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 教师（个人）统计看板
 */
@Tag(name = "统计看板", description = "教师个人统计")
@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatsController {

    private final StatsService statsService;

    @Operation(summary = "我的统计概览（题目/试卷/生成记录 + 近 7 天趋势）")
    @GetMapping("/overview")
    public Result<StatsOverviewVO> overview() {
        return Result.ok(statsService.overview());
    }
}

package com.aiqgen.stat.controller;

import com.aiqgen.common.result.Result;
import com.aiqgen.stat.dto.AdminStatsVO;
import com.aiqgen.stat.service.StatsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端（团队）统计看板
 */
@Tag(name = "管理统计", description = "团队总览统计（管理员）")
@RestController
@RequestMapping("/api/admin/stats")
@RequiredArgsConstructor
public class StatsAdminController {

    private final StatsService statsService;

    @Operation(summary = "团队统计概览（用户/题目/试卷/生成/LLM 调用与配额/学科分布/趋势）")
    @GetMapping("/overview")
    public Result<AdminStatsVO> overview() {
        return Result.ok(statsService.adminOverview());
    }
}

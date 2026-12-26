package com.aiqgen.llm.controller;

import com.aiqgen.common.result.PageResult;
import com.aiqgen.common.result.Result;
import com.aiqgen.llm.dto.LlmCallLogDetailVO;
import com.aiqgen.llm.dto.LlmCallLogVO;
import com.aiqgen.llm.dto.LlmConfigUpdateRequest;
import com.aiqgen.llm.dto.LlmConfigVO;
import com.aiqgen.llm.service.LlmCallLogService;
import com.aiqgen.llm.service.LlmConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 大模型接口配置与调用日志（管理员）
 */
@Tag(name = "模型配置", description = "大模型接口参数、连通测试与调用日志（管理员）")
@RestController
@RequestMapping("/api/admin/llm")
@RequiredArgsConstructor
public class LlmAdminController {

    private final LlmConfigService llmConfigService;
    private final LlmCallLogService llmCallLogService;

    @Operation(summary = "当前生效配置（apiKey 掩码）")
    @GetMapping("/config")
    public Result<LlmConfigVO> getConfig() {
        return Result.ok(llmConfigService.getVo());
    }

    @Operation(summary = "保存配置（apiKey 留空表示不修改）")
    @PutMapping("/config")
    public Result<LlmConfigVO> saveConfig(@Valid @RequestBody LlmConfigUpdateRequest req) {
        return Result.ok(llmConfigService.save(req));
    }

    @Operation(summary = "连通性测试（真实最小请求）")
    @PostMapping("/test")
    public Result<LlmConfigVO> test() {
        return Result.ok(llmConfigService.test());
    }

    @Operation(summary = "调用日志分页（业务类型/状态/关键词筛选）")
    @GetMapping("/call-logs")
    public Result<PageResult<LlmCallLogVO>> callLogs(@RequestParam(required = false) String businessType,
                                                     @RequestParam(required = false) String status,
                                                     @RequestParam(required = false) String keyword,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "10") int size) {
        return Result.ok(llmCallLogService.page(businessType, status, keyword, page, size));
    }

    @Operation(summary = "调用日志详情（含请求/响应原文）")
    @GetMapping("/call-logs/{id}")
    public Result<LlmCallLogDetailVO> callLogDetail(@PathVariable Long id) {
        return Result.ok(llmCallLogService.detail(id));
    }
}

package com.aiqgen.llm.controller;

import com.aiqgen.common.result.Result;
import com.aiqgen.llm.dto.LlmConfigUpdateRequest;
import com.aiqgen.llm.dto.LlmConfigVO;
import com.aiqgen.llm.service.LlmConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 大模型接口配置（管理员）
 */
@Tag(name = "模型配置", description = "大模型接口参数与连通测试（管理员）")
@RestController
@RequestMapping("/api/admin/llm")
@RequiredArgsConstructor
public class LlmAdminController {

    private final LlmConfigService llmConfigService;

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
}

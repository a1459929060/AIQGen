package com.aiqgen.llm.controller;

import com.aiqgen.common.result.Result;
import com.aiqgen.llm.dto.PromptTemplateUpsertRequest;
import com.aiqgen.llm.dto.PromptTemplateVO;
import com.aiqgen.llm.service.PromptTemplateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 提示词模板管理（管理员）
 */
@Tag(name = "提示词模板", description = "按题型维护模板与试运行（管理员）")
@RestController
@RequestMapping("/api/admin/prompt-templates")
@RequiredArgsConstructor
public class PromptTemplateAdminController {

    private final PromptTemplateService templateService;

    @Operation(summary = "模板列表（平台内置 + 本空间自定义）")
    @GetMapping
    public Result<List<PromptTemplateVO>> list(@RequestParam(required = false) String type,
                                               @RequestParam(required = false) String keyword) {
        return Result.ok(templateService.list(type, keyword));
    }

    @Operation(summary = "新增模板（本空间）")
    @PostMapping
    public Result<PromptTemplateVO> create(@Valid @RequestBody PromptTemplateUpsertRequest req) {
        return Result.ok(templateService.create(req));
    }

    @Operation(summary = "修改模板（仅本空间自定义）")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @Valid @RequestBody PromptTemplateUpsertRequest req) {
        templateService.update(id, req);
        return Result.ok();
    }

    @Operation(summary = "启用/停用模板")
    @PutMapping("/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id, @RequestParam boolean enabled) {
        templateService.updateStatus(id, enabled);
        return Result.ok();
    }

    @Operation(summary = "删除模板（平台内置禁止）")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        templateService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "模板试运行（真实调用一次）")
    @PostMapping("/{id}/test")
    public Result<String> test(@PathVariable Long id, @RequestBody(required = false) Map<String, String> variables) {
        return Result.ok(templateService.test(id, variables == null ? Map.of() : variables));
    }

    @Operation(summary = "模板变量清单")
    @GetMapping("/variables")
    public Result<List<Map<String, String>>> variables() {
        return Result.ok(templateService.variables());
    }
}

package com.aiqgen.question.controller;

import com.aiqgen.common.result.PageResult;
import com.aiqgen.common.result.Result;
import com.aiqgen.question.dto.QuestionVO;
import com.aiqgen.question.dto.ReviewRequest;
import com.aiqgen.question.service.QuestionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 试题审核接口（管理员/团队管理员）
 */
@Tag(name = "试题审核", description = "待审核队列、通过/驳回（管理员）")
@RestController
@RequestMapping("/api/admin/questions")
@RequiredArgsConstructor
public class QuestionAdminController {

    private final QuestionService questionService;

    @Operation(summary = "审核列表（status 默认 pending；all 表示全部）")
    @GetMapping
    public Result<PageResult<QuestionVO>> list(@RequestParam(defaultValue = "pending") String status,
                                               @RequestParam(required = false) Long subjectId,
                                               @RequestParam(required = false) String type,
                                               @RequestParam(required = false) String keyword,
                                               @RequestParam(defaultValue = "1") int page,
                                               @RequestParam(defaultValue = "10") int size) {
        return Result.ok(questionService.adminSearch(status, subjectId, type, keyword, page, size));
    }

    @Operation(summary = "审核（approve 通过 / reject 驳回，驳回必须附原因）")
    @PutMapping("/{id}/review")
    public Result<Void> review(@PathVariable Long id, @Valid @RequestBody ReviewRequest req) {
        questionService.review(id, req.getDecision(), req.getReason());
        return Result.ok();
    }
}

package com.aiqgen.question.controller;

import com.aiqgen.common.result.PageResult;
import com.aiqgen.common.result.Result;
import com.aiqgen.question.dto.QuestionUpdateRequest;
import com.aiqgen.question.dto.QuestionVO;
import com.aiqgen.question.dto.ShelfRequest;
import com.aiqgen.question.service.QuestionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

/**
 * 题库接口（教师端）：检索、详情、编辑、删除、上下架
 */
@Tag(name = "题库", description = "题库检索、校对与上下架")
@RestController
@RequestMapping("/api/questions")
@RequiredArgsConstructor
public class QuestionController {

    private final QuestionService questionService;

    @Operation(summary = "题库检索分页（scope=all 正式题库 / scope=mine 我的题目）")
    @GetMapping
    public Result<PageResult<QuestionVO>> list(@RequestParam(defaultValue = "all") String scope,
                                               @RequestParam(required = false) Long subjectId,
                                               @RequestParam(required = false) Long chapterId,
                                               @RequestParam(required = false) String knowledgePointIds,
                                               @RequestParam(required = false) String type,
                                               @RequestParam(required = false) String difficulty,
                                               @RequestParam(required = false) String status,
                                               @RequestParam(required = false) String keyword,
                                               @RequestParam(defaultValue = "1") int page,
                                               @RequestParam(defaultValue = "10") int size) {
        return Result.ok(questionService.search(scope, subjectId, chapterId, parseIds(knowledgePointIds),
                type, difficulty, status, keyword, page, size));
    }

    @Operation(summary = "试题详情")
    @GetMapping("/{id}")
    public Result<QuestionVO> detail(@PathVariable Long id) {
        return Result.ok(questionService.detail(id));
    }

    @Operation(summary = "修改试题（仅创建者/管理员；团队空间编辑后回退待审核）")
    @PutMapping("/{id}")
    public Result<QuestionVO> update(@PathVariable Long id, @Valid @RequestBody QuestionUpdateRequest req) {
        return Result.ok(questionService.update(id, req));
    }

    @Operation(summary = "删除试题（仅创建者/管理员；被试卷引用禁止删除）")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        questionService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "上架/下架（仅创建者/管理员）")
    @PutMapping("/{id}/shelf")
    public Result<Void> updateShelf(@PathVariable Long id, @Valid @RequestBody ShelfRequest req) {
        questionService.updateShelf(id, req.getOnShelf());
        return Result.ok();
    }

    private List<Long> parseIds(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Long::valueOf)
                .toList();
    }
}

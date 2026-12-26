package com.aiqgen.subject.controller;

import com.aiqgen.common.result.Result;
import com.aiqgen.subject.dto.*;
import com.aiqgen.subject.service.SubjectService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 分类体系管理（admin：团队管理员 / 个人用户维护个人空间分类）
 * 平台公共分类只读，空间只能维护自己创建的学科及其下章节/知识点。
 */
@Tag(name = "分类管理", description = "学科/章节/知识点三级 CRUD（管理员）")
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class SubjectAdminController {

    private final SubjectService subjectService;

    @Operation(summary = "学科列表（本空间私有 + 平台公共）")
    @GetMapping("/subjects")
    public Result<List<SubjectAdminVO>> listSubjects() {
        return Result.ok(subjectService.listAdminSubjects());
    }

    @Operation(summary = "新增学科")
    @PostMapping("/subjects")
    public Result<SubjectAdminVO> createSubject(@Valid @RequestBody SubjectUpsertRequest req) {
        return Result.ok(subjectService.createSubject(req));
    }

    @Operation(summary = "修改学科")
    @PutMapping("/subjects/{id}")
    public Result<Void> updateSubject(@PathVariable Long id, @Valid @RequestBody SubjectUpsertRequest req) {
        subjectService.updateSubject(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除学科")
    @DeleteMapping("/subjects/{id}")
    public Result<Void> deleteSubject(@PathVariable Long id) {
        subjectService.deleteSubject(id);
        return Result.ok();
    }

    @Operation(summary = "章节列表（按学科）")
    @GetMapping("/chapters")
    public Result<List<ChapterAdminVO>> listChapters(@RequestParam Long subjectId) {
        return Result.ok(subjectService.listAdminChapters(subjectId));
    }

    @Operation(summary = "新增章节")
    @PostMapping("/chapters")
    public Result<ChapterAdminVO> createChapter(@Valid @RequestBody ChapterUpsertRequest req) {
        return Result.ok(subjectService.createChapter(req));
    }

    @Operation(summary = "修改章节")
    @PutMapping("/chapters/{id}")
    public Result<Void> updateChapter(@PathVariable Long id, @Valid @RequestBody ChapterUpsertRequest req) {
        subjectService.updateChapter(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除章节")
    @DeleteMapping("/chapters/{id}")
    public Result<Void> deleteChapter(@PathVariable Long id) {
        subjectService.deleteChapter(id);
        return Result.ok();
    }

    @Operation(summary = "知识点列表（按章节或学科）")
    @GetMapping("/knowledge-points")
    public Result<List<KnowledgePointAdminVO>> listKnowledgePoints(@RequestParam(required = false) Long chapterId,
                                                                   @RequestParam(required = false) Long subjectId) {
        return Result.ok(subjectService.listAdminKnowledgePoints(chapterId, subjectId));
    }

    @Operation(summary = "新增知识点")
    @PostMapping("/knowledge-points")
    public Result<KnowledgePointAdminVO> createKnowledgePoint(@Valid @RequestBody KnowledgePointUpsertRequest req) {
        return Result.ok(subjectService.createKnowledgePoint(req));
    }

    @Operation(summary = "修改知识点")
    @PutMapping("/knowledge-points/{id}")
    public Result<Void> updateKnowledgePoint(@PathVariable Long id, @Valid @RequestBody KnowledgePointUpsertRequest req) {
        subjectService.updateKnowledgePoint(id, req);
        return Result.ok();
    }

    @Operation(summary = "删除知识点")
    @DeleteMapping("/knowledge-points/{id}")
    public Result<Void> deleteKnowledgePoint(@PathVariable Long id) {
        subjectService.deleteKnowledgePoint(id);
        return Result.ok();
    }
}

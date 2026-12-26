package com.aiqgen.subject.controller;

import com.aiqgen.common.result.Result;
import com.aiqgen.subject.dto.KnowledgePointVO;
import com.aiqgen.subject.dto.SubjectNode;
import com.aiqgen.subject.service.SubjectService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 分类体系（教师端）：学科树浏览与知识点检索
 */
@Tag(name = "分类体系", description = "学科/章节/知识点浏览与检索")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SubjectController {

    private final SubjectService subjectService;

    @Operation(summary = "学科树（平台公共 + 本空间私有合并，仅启用）")
    @GetMapping("/subjects/tree")
    public Result<List<SubjectNode>> tree() {
        return Result.ok(subjectService.getTree());
    }

    @Operation(summary = "知识点检索（按学科/章节/关键字）")
    @GetMapping("/knowledge-points")
    public Result<List<KnowledgePointVO>> listKnowledgePoints(@RequestParam(required = false) Long subjectId,
                                                              @RequestParam(required = false) Long chapterId,
                                                              @RequestParam(required = false) String keyword) {
        return Result.ok(subjectService.listKnowledgePoints(subjectId, chapterId, keyword));
    }
}

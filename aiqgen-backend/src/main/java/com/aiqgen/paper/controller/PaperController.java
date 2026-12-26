package com.aiqgen.paper.controller;

import com.aiqgen.common.result.PageResult;
import com.aiqgen.common.result.Result;
import com.aiqgen.export.service.PaperExportService;
import com.aiqgen.paper.dto.*;
import com.aiqgen.paper.service.PaperService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * 试卷接口：手动/自动组卷、试卷管理、预览与导出
 */
@Tag(name = "试卷管理", description = "组卷、试卷管理、预览与导出")
@RestController
@RequestMapping("/api/papers")
@RequiredArgsConstructor
public class PaperController {

    private final PaperService paperService;
    private final PaperExportService exportService;

    @Operation(summary = "我的试卷分页（标题/状态筛选）")
    @GetMapping
    public Result<PageResult<PaperVO>> list(@RequestParam(required = false) String keyword,
                                            @RequestParam(required = false) String status,
                                            @RequestParam(defaultValue = "1") int page,
                                            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(paperService.list(keyword, status, page, size));
    }

    @Operation(summary = "手动组卷（勾选题目）")
    @PostMapping
    public Result<PaperDetailVO> create(@Valid @RequestBody PaperCreateRequest req) {
        return Result.ok(paperService.createManual(req));
    }

    @Operation(summary = "条件自动组卷")
    @PostMapping("/auto")
    public Result<AutoPaperResult> autoCreate(@Valid @RequestBody AutoPaperRequest req) {
        return Result.ok(paperService.autoCreate(req));
    }

    @Operation(summary = "试卷详情")
    @GetMapping("/{id}")
    public Result<PaperDetailVO> detail(@PathVariable Long id) {
        return Result.ok(paperService.detail(id));
    }

    @Operation(summary = "试卷预览（与详情同结构，考生视角数据）")
    @GetMapping("/{id}/preview")
    public Result<PaperDetailVO> preview(@PathVariable Long id) {
        return Result.ok(paperService.detail(id));
    }

    @Operation(summary = "修改试卷（标题/说明、题目顺序与分值）")
    @PutMapping("/{id}")
    public Result<PaperDetailVO> update(@PathVariable Long id, @Valid @RequestBody PaperUpdateRequest req) {
        return Result.ok(paperService.update(id, req));
    }

    @Operation(summary = "草稿/发布")
    @PutMapping("/{id}/status")
    public Result<PaperDetailVO> updateStatus(@PathVariable Long id, @Valid @RequestBody PaperStatusRequest req) {
        return Result.ok(paperService.updateStatus(id, req.getStatus()));
    }

    @Operation(summary = "删除试卷")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        paperService.delete(id);
        return Result.ok();
    }

    @Operation(summary = "导出试卷（format=docx|pdf，includeAnswer=true 教师卷）")
    @GetMapping("/{id}/export")
    public ResponseEntity<byte[]> export(@PathVariable Long id,
                                         @RequestParam(defaultValue = "docx") String format,
                                         @RequestParam(defaultValue = "false") boolean includeAnswer) {
        PaperDetailVO paper = paperService.detail(id);
        byte[] bytes;
        String contentType;
        String ext;
        if ("pdf".equalsIgnoreCase(format)) {
            bytes = exportService.exportPdf(paper, includeAnswer);
            contentType = "application/pdf";
            ext = "pdf";
        } else {
            bytes = exportService.exportDocx(paper, includeAnswer);
            contentType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            ext = "docx";
        }
        String safeTitle = paper.getTitle() == null ? "试卷" : paper.getTitle().replaceAll("[\\\\/:*?\"<>|]", "_");
        String filename = safeTitle + "_" + (includeAnswer ? "教师卷" : "学生卷") + "." + ext;
        String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename*=UTF-8''" + encoded)
                .contentType(MediaType.parseMediaType(contentType))
                .body(bytes);
    }
}

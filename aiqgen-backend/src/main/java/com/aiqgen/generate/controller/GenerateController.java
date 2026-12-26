package com.aiqgen.generate.controller;

import com.aiqgen.common.result.PageResult;
import com.aiqgen.common.result.Result;
import com.aiqgen.generate.dto.*;
import com.aiqgen.generate.service.GenerateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * AI 试题生成接口：批量生成 / 草稿保存 / 单题重生成 / 提交审核 / 生成记录
 */
@Tag(name = "AI 生成", description = "试题生成、校对与提交审核")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class GenerateController {

    private final GenerateService generateService;

    @Operation(summary = "按参数批量生成（同步长请求，60s 超时）")
    @PostMapping("/generate/questions")
    public Result<GenerateResponse> generate(@Valid @RequestBody GenerateRequest req) {
        return Result.ok(generateService.generate(req));
    }

    @Operation(summary = "基于题库原题生成变式题（同考点、不同情境）")
    @PostMapping("/generate/variants")
    public Result<GenerateResponse> generateVariants(@Valid @RequestBody VariantRequest req) {
        return Result.ok(generateService.generateVariants(req));
    }

    @Operation(summary = "保存草稿修改（整批）")
    @PutMapping("/generate/drafts/{recordId}")
    public Result<Void> saveDraft(@PathVariable Long recordId, @Valid @RequestBody DraftSaveRequest req) {
        generateService.saveDraft(recordId, req);
        return Result.ok();
    }

    @Operation(summary = "单题重新生成")
    @PostMapping("/generate/drafts/{recordId}/questions/{seqNo}/regenerate")
    public Result<DraftQuestionDTO> regenerate(@PathVariable Long recordId,
                                               @PathVariable Integer seqNo,
                                               @Valid @RequestBody RegenerateRequest req) {
        return Result.ok(generateService.regenerate(recordId, seqNo, req.getReason()));
    }

    @Operation(summary = "草稿提交审核（团队→pending 待审核；个人→approved 直接入库）")
    @PostMapping("/questions/submit")
    public Result<Integer> submit(@Valid @RequestBody SubmitRequest req) {
        return Result.ok(generateService.submit(req));
    }

    @Operation(summary = "我的生成记录分页")
    @GetMapping("/generate/records")
    public Result<PageResult<RecordVO>> records(@RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "10") int size) {
        return Result.ok(generateService.records(page, size));
    }

    @Operation(summary = "生成记录详情（含草稿题）")
    @GetMapping("/generate/records/{id}")
    public Result<RecordDetailVO> recordDetail(@PathVariable Long id) {
        return Result.ok(generateService.recordDetail(id));
    }
}

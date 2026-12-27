package com.aiqgen.generate.service;

import com.aiqgen.auth.entity.Team;
import com.aiqgen.auth.mapper.TeamMapper;
import com.aiqgen.common.context.LoginUser;
import com.aiqgen.common.context.SecurityUtils;
import com.aiqgen.common.enums.ErrorCode;
import com.aiqgen.common.exception.BizException;
import com.aiqgen.common.result.PageResult;
import com.aiqgen.generate.dto.*;
import com.aiqgen.generate.entity.AiDraft;
import com.aiqgen.generate.entity.GenerateRecord;
import com.aiqgen.generate.mapper.AiDraftMapper;
import com.aiqgen.generate.mapper.GenerateRecordMapper;
import com.aiqgen.llm.entity.PromptTemplate;
import com.aiqgen.llm.service.LlmConfigService;
import com.aiqgen.llm.service.PromptTemplateService;
import com.aiqgen.llm.support.*;
import com.aiqgen.question.entity.Question;
import com.aiqgen.question.entity.QuestionKnowledge;
import com.aiqgen.question.mapper.QuestionKnowledgeMapper;
import com.aiqgen.question.mapper.QuestionMapper;
import com.aiqgen.subject.entity.Chapter;
import com.aiqgen.subject.entity.KnowledgePoint;
import com.aiqgen.subject.entity.Subject;
import com.aiqgen.subject.mapper.ChapterMapper;
import com.aiqgen.subject.mapper.KnowledgePointMapper;
import com.aiqgen.subject.mapper.SubjectMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.stream.Collectors;

/**
 * AI 试题生成服务：参数校验 → 配额 → 渲染模板 → 调用 → 解析 → 草稿/记录；
 * 单题重生成、草稿保存、提交审核、生成记录查询。
 */
@Service
@RequiredArgsConstructor
public class GenerateService {

    private static final Map<String, String> TYPE_CN = Map.of(
            "single", "单选题", "multiple", "多选题", "judge", "判断题", "fill", "填空题", "short", "简答题");
    private static final Map<String, String> DIFF_CN = Map.of(
            "easy", "容易", "medium", "中等", "hard", "困难");

    private final SubjectMapper subjectMapper;
    private final ChapterMapper chapterMapper;
    private final KnowledgePointMapper knowledgePointMapper;
    private final TeamMapper teamMapper;
    private final GenerateRecordMapper recordMapper;
    private final AiDraftMapper draftMapper;
    private final QuestionMapper questionMapper;
    private final QuestionKnowledgeMapper questionKnowledgeMapper;
    private final PromptTemplateService templateService;
    private final LlmConfigService llmConfigService;
    private final LlmClient llmClient;
    private final JsonRobustParser jsonRobustParser;
    private final ObjectMapper objectMapper;

    // ==================== 生成 ====================

    @Transactional
    public GenerateResponse generate(GenerateRequest req) {
        LoginUser me = SecurityUtils.getCurrentUser();

        // 1. 校验学科/章节/知识点
        Subject subject = mustVisibleSubject(req.getSubjectId());
        if (req.getChapterId() != null) {
            Chapter chapter = chapterMapper.selectById(req.getChapterId());
            if (chapter == null || !chapter.getSubjectId().equals(subject.getId())
                    || (chapter.getTeamId() != null && !chapter.getTeamId().equals(me.getTeamId()))) {
                throw new BizException(ErrorCode.PARAM_ERROR, "章节与学科不匹配");
            }
        }
        List<KnowledgePoint> kps = validateKnowledgePoints(req.getKnowledgePointIds(), subject.getId());

        // 2. 配额
        llmConfigService.checkQuota(me.getTeamId());

        // 3. 模板
        PromptTemplate template = templateService.getEnabled(req.getQuestionType(), me.getTeamId());
        if (template == null) {
            throw new BizException(ErrorCode.LLM_CALL_FAILED, "题型「" + TYPE_CN.get(req.getQuestionType()) + "」的提示词模板未配置");
        }

        // 4. 渲染
        Map<String, String> vars = buildVars(subject, req, kps);
        String system = templateService.render(template.getSystemPrompt(), vars);
        String user = templateService.render(template.getUserPrompt(), vars);

        // 5. 调用
        LlmResult result = llmClient.chat(
                CallContext.builder()
                        .teamId(me.getTeamId())
                        .userId(me.getUserId())
                        .businessType("generate")
                        .templateId(template.getId())
                        .questionCount(req.getQuestionCount())
                        .questionType(req.getQuestionType())
                        .build(),
                system, user, llmConfigService.getEffective(me.getTeamId()));

        // 6. 解析
        ParseResult parsed = jsonRobustParser.parse(result.getContent(), req.getQuestionCount());
        int failCount = req.getQuestionCount() - parsed.getSuccessCount();

        // 7. 记录 + 草稿
        GenerateRecord record = new GenerateRecord();
        record.setTeamId(me.getTeamId());
        record.setUserId(me.getUserId());
        record.setBusinessType("generate");
        record.setSubjectId(req.getSubjectId());
        record.setParamsJson(writeJson(req));
        record.setPromptContent("【system】\n" + system + "\n\n【user】\n" + user);
        record.setResponseContent(result.getContent());
        record.setQuestionCount(req.getQuestionCount());
        record.setSuccessCount(parsed.getSuccessCount());
        record.setStatus(parsed.getSuccessCount() == 0 ? "fail" : (failCount > 0 ? "partial" : "success"));
        record.setErrorMsg(parsed.getError());
        record.setDurationMs(result.getDurationMs());
        record.setModel(result.getModel());
        recordMapper.insert(record);

        List<DraftQuestionDTO> questions = new ArrayList<>();
        int seq = 0;
        for (ParsedQuestion pq : parsed.getQuestions()) {
            AiDraft draft = new AiDraft();
            draft.setTeamId(me.getTeamId());
            draft.setRecordId(record.getId());
            draft.setUserId(me.getUserId());
            draft.setSeqNo(seq);
            draft.setSubjectId(req.getSubjectId());
            draft.setChapterId(req.getChapterId());
            draft.setType(pq.getType());
            draft.setDifficulty(req.getDifficulty());
            draft.setScore(req.getScore());
            draft.setStem(pq.getStem());
            draft.setOptions(pq.getOptions().isEmpty() ? null : writeJson(pq.getOptions()));
            draft.setAnswer(toAnswerText(pq.getType(), pq.getAnswer()));
            draft.setAnalysis(pq.getAnalysis());
            draft.setKnowledgePointIds(writeJson(req.getKnowledgePointIds()));
            draft.setStatus("editing");
            draftMapper.insert(draft);
            questions.add(toDto(draft, pq.getAnswer()));
            seq++;
        }

        GenerateResponse resp = new GenerateResponse();
        resp.setRecordId(record.getId());
        resp.setSuccessCount(parsed.getSuccessCount());
        resp.setFailCount(failCount);
        resp.setModel(result.getModel());
        resp.setDurationMs(result.getDurationMs());
        resp.setErrorMsg(parsed.getError());
        resp.setQuestions(questions);
        return resp;
    }

    // ==================== 变式出题 ====================

    /**
     * 基于题库原题生成同考点、不同情境的变式题（模板 type=variant），结果同样进入草稿与生成记录，
     * 复用现有的草稿编辑、单题重生成与提交审核流程。
     */
    @Transactional
    public GenerateResponse generateVariants(VariantRequest req) {
        LoginUser me = SecurityUtils.getCurrentUser();
        Question origin = questionMapper.selectById(req.getQuestionId());
        if (origin == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "原题不存在");
        }
        if (!"approved".equals(origin.getStatus())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "只能对已通过审核的题目生成变式题");
        }
        llmConfigService.checkQuota(me.getTeamId());
        PromptTemplate template = templateService.getEnabled("variant", me.getTeamId());
        if (template == null) {
            throw new BizException(ErrorCode.LLM_CALL_FAILED, "变式题提示词模板未配置");
        }
        String difficulty = StringUtils.hasText(req.getDifficulty()) ? req.getDifficulty() : origin.getDifficulty();
        Subject subject = subjectMapper.selectById(origin.getSubjectId());
        List<Long> kpIds = questionKnowledgeMapper.selectList(new LambdaQueryWrapper<QuestionKnowledge>()
                        .eq(QuestionKnowledge::getQuestionId, origin.getId()))
                .stream().map(QuestionKnowledge::getKnowledgePointId).toList();
        String kpNames = kpIds.isEmpty() ? "" : knowledgePointMapper.selectBatchIds(kpIds).stream()
                .map(KnowledgePoint::getName).collect(Collectors.joining("、"));

        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("subject_name", subject == null ? "" : subject.getName());
        vars.put("knowledge_points", kpNames);
        vars.put("question_type", TYPE_CN.getOrDefault(origin.getType(), origin.getType()));
        vars.put("question_count", String.valueOf(req.getCount()));
        vars.put("difficulty", DIFF_CN.getOrDefault(difficulty, difficulty));
        vars.put("score", String.valueOf(origin.getScore()));
        vars.put("extra_requirements", StringUtils.hasText(req.getRequirement()) ? req.getRequirement() : "");
        vars.put("original_stem", origin.getStem());
        vars.put("original_answer", origin.getAnswer() == null ? "" : origin.getAnswer());
        vars.put("original_analysis", origin.getAnalysis() == null ? "" : origin.getAnalysis());
        String system = templateService.render(template.getSystemPrompt(), vars);
        String user = templateService.render(template.getUserPrompt(), vars);

        LlmResult result = llmClient.chat(
                CallContext.builder()
                        .teamId(me.getTeamId())
                        .userId(me.getUserId())
                        .businessType("variant")
                        .templateId(template.getId())
                        .questionCount(req.getCount())
                        .questionType(origin.getType())
                        .build(),
                system, user, llmConfigService.getEffective(me.getTeamId()));

        ParseResult parsed = jsonRobustParser.parse(result.getContent(), req.getCount());
        int failCount = req.getCount() - parsed.getSuccessCount();

        GenerateRecord record = new GenerateRecord();
        record.setTeamId(me.getTeamId());
        record.setUserId(me.getUserId());
        record.setBusinessType("variant");
        record.setSubjectId(origin.getSubjectId());
        record.setParamsJson(writeJson(req));
        record.setPromptContent("【system】\n" + system + "\n\n【user】\n" + user);
        record.setResponseContent(result.getContent());
        record.setQuestionCount(req.getCount());
        record.setSuccessCount(parsed.getSuccessCount());
        record.setStatus(parsed.getSuccessCount() == 0 ? "fail" : (failCount > 0 ? "partial" : "success"));
        record.setErrorMsg(parsed.getError());
        record.setDurationMs(result.getDurationMs());
        record.setModel(result.getModel());
        recordMapper.insert(record);

        List<DraftQuestionDTO> questions = new ArrayList<>();
        int seq = 0;
        for (ParsedQuestion pq : parsed.getQuestions()) {
            AiDraft draft = new AiDraft();
            draft.setTeamId(me.getTeamId());
            draft.setRecordId(record.getId());
            draft.setUserId(me.getUserId());
            draft.setSeqNo(seq);
            draft.setSubjectId(origin.getSubjectId());
            draft.setChapterId(origin.getChapterId());
            draft.setType(pq.getType() == null ? origin.getType() : pq.getType());
            draft.setDifficulty(difficulty);
            draft.setScore(origin.getScore());
            draft.setStem(pq.getStem());
            draft.setOptions(pq.getOptions().isEmpty() ? null : writeJson(pq.getOptions()));
            draft.setAnswer(toAnswerText(draft.getType(), pq.getAnswer()));
            draft.setAnalysis(pq.getAnalysis());
            draft.setKnowledgePointIds(writeJson(kpIds));
            draft.setStatus("editing");
            draftMapper.insert(draft);
            questions.add(toDto(draft, pq.getAnswer()));
            seq++;
        }

        GenerateResponse resp = new GenerateResponse();
        resp.setRecordId(record.getId());
        resp.setSuccessCount(parsed.getSuccessCount());
        resp.setFailCount(failCount);
        resp.setModel(result.getModel());
        resp.setDurationMs(result.getDurationMs());
        resp.setErrorMsg(parsed.getError());
        resp.setQuestions(questions);
        return resp;
    }

    // ==================== 单题重生成 ====================

    @Transactional
    public DraftQuestionDTO regenerate(Long recordId, Integer seqNo, String reason) {
        LoginUser me = SecurityUtils.getCurrentUser();
        AiDraft draft = mustOwnDraft(recordId, seqNo, me.getUserId());

        llmConfigService.checkQuota(me.getTeamId());
        PromptTemplate template = templateService.getEnabled(draft.getType(), me.getTeamId());
        if (template == null) {
            throw new BizException(ErrorCode.LLM_CALL_FAILED, "该题型的提示词模板未配置");
        }
        Subject subject = subjectMapper.selectById(draft.getSubjectId());
        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("subject_name", subject == null ? "" : subject.getName());
        vars.put("knowledge_points", String.join("、", kpNames(draft.getKnowledgePointIds())));
        vars.put("question_type", TYPE_CN.getOrDefault(draft.getType(), draft.getType()));
        vars.put("question_count", "1");
        vars.put("difficulty", DIFF_CN.getOrDefault(draft.getDifficulty(), draft.getDifficulty()));
        vars.put("score", String.valueOf(draft.getScore()));
        vars.put("extra_requirements",
                "原题题干：" + draft.getStem() + "；原答案：" + draft.getAnswer()
                        + (StringUtils.hasText(reason) ? "；重生成原因：" + reason : "") + "。请生成与上述原题不同情境的同类题目。");
        String system = templateService.render(template.getSystemPrompt(), vars);
        String user = templateService.render(template.getUserPrompt(), vars);

        LlmResult result = llmClient.chat(
                CallContext.builder()
                        .teamId(me.getTeamId())
                        .userId(me.getUserId())
                        .businessType("regenerate")
                        .templateId(template.getId())
                        .questionCount(1)
                        .questionType(draft.getType())
                        .build(),
                system, user, llmConfigService.getEffective(me.getTeamId()));

        ParseResult parsed = jsonRobustParser.parse(result.getContent(), 1);
        if (parsed.getQuestions().isEmpty()) {
            saveRegenerateRecord(recordId, me, draft, result, "fail", parsed.getError());
            throw new BizException(ErrorCode.LLM_CALL_FAILED, "单题重新生成失败：" + (parsed.getError() == null ? "解析失败" : parsed.getError()));
        }
        ParsedQuestion pq = parsed.getQuestions().get(0);

        AiDraft update = new AiDraft();
        update.setId(draft.getId());
        update.setType(pq.getType());
        update.setStem(pq.getStem());
        update.setOptions(pq.getOptions().isEmpty() ? null : writeJson(pq.getOptions()));
        update.setAnswer(toAnswerText(pq.getType(), pq.getAnswer()));
        update.setAnalysis(pq.getAnalysis());
        draftMapper.updateById(update);
        draft.setStem(pq.getStem());
        draft.setOptions(update.getOptions());
        draft.setAnswer(update.getAnswer());
        draft.setAnalysis(pq.getAnalysis());
        draft.setType(pq.getType());

        saveRegenerateRecord(recordId, me, draft, result, "success", null);
        return toDto(draft, pq.getAnswer());
    }

    private void saveRegenerateRecord(Long recordId, LoginUser me, AiDraft draft, LlmResult result, String status, String error) {
        GenerateRecord record = new GenerateRecord();
        record.setTeamId(me.getTeamId());
        record.setUserId(me.getUserId());
        record.setBusinessType("regenerate");
        record.setSubjectId(draft.getSubjectId());
        record.setQuestionCount(1);
        record.setSuccessCount("success".equals(status) ? 1 : 0);
        record.setStatus(status);
        record.setErrorMsg(error);
        record.setDurationMs(result.getDurationMs());
        record.setModel(result.getModel());
        recordMapper.insert(record);
    }

    // ==================== 草稿保存 / 提交 ====================

    @Transactional
    public void saveDraft(Long recordId, DraftSaveRequest req) {
        LoginUser me = SecurityUtils.getCurrentUser();
        mustOwnRecord(recordId, me.getUserId());
        List<AiDraft> drafts = draftMapper.selectList(new LambdaQueryWrapper<AiDraft>()
                .eq(AiDraft::getRecordId, recordId)
                .eq(AiDraft::getUserId, me.getUserId()));
        Map<Integer, AiDraft> bySeq = drafts.stream().collect(Collectors.toMap(AiDraft::getSeqNo, d -> d));
        for (DraftQuestionDTO q : req.getQuestions()) {
            AiDraft draft = bySeq.get(q.getSeqNo());
            if (draft == null || !"editing".equals(draft.getStatus())) {
                continue;
            }
            AiDraft update = new AiDraft();
            update.setId(draft.getId());
            update.setStem(q.getStem());
            update.setOptions(q.getOptions() == null || q.getOptions().isEmpty() ? null : writeJson(q.getOptions()));
            update.setAnswer(toAnswerText(draft.getType(), q.getAnswer()));
            update.setAnalysis(q.getAnalysis());
            update.setDifficulty(q.getDifficulty());
            update.setScore(q.getScore());
            if (q.getKnowledgePointIds() != null && !q.getKnowledgePointIds().isEmpty()) {
                validateKnowledgePoints(q.getKnowledgePointIds(), draft.getSubjectId());
                update.setKnowledgePointIds(writeJson(q.getKnowledgePointIds()));
            }
            draftMapper.updateById(update);
        }
    }

    @Transactional
    public int submit(SubmitRequest req) {
        LoginUser me = SecurityUtils.getCurrentUser();
        mustOwnRecord(req.getRecordId(), me.getUserId());
        Team team = teamMapper.selectById(me.getTeamId());
        boolean personal = team != null && "personal".equals(team.getType());

        List<AiDraft> drafts = draftMapper.selectList(new LambdaQueryWrapper<AiDraft>()
                .eq(AiDraft::getRecordId, req.getRecordId())
                .eq(AiDraft::getUserId, me.getUserId())
                .eq(AiDraft::getStatus, "editing")
                .in(AiDraft::getSeqNo, req.getSeqNos()));
        if (drafts.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_ERROR, "没有可提交的草稿题");
        }
        int submitted = 0;
        for (AiDraft draft : drafts) {
            Question q = new Question();
            q.setTeamId(me.getTeamId());
            q.setSubjectId(draft.getSubjectId());
            q.setChapterId(draft.getChapterId());
            q.setType(draft.getType());
            q.setDifficulty(draft.getDifficulty());
            q.setScore(draft.getScore());
            q.setStem(draft.getStem());
            q.setOptions(draft.getOptions());
            q.setAnswer(draft.getAnswer());
            q.setAnalysis(draft.getAnalysis());
            q.setSource("ai");
            q.setStatus(personal ? "approved" : "pending");
            q.setOnShelf(1);
            q.setCreatorId(me.getUserId());
            questionMapper.insert(q);

            List<Long> kpIds = readLongList(draft.getKnowledgePointIds());
            for (Long kpId : kpIds) {
                QuestionKnowledge qk = new QuestionKnowledge();
                qk.setQuestionId(q.getId());
                qk.setKnowledgePointId(kpId);
                questionKnowledgeMapper.insert(qk);
            }

            AiDraft update = new AiDraft();
            update.setId(draft.getId());
            update.setStatus("submitted");
            draftMapper.updateById(update);
            submitted++;
        }
        return submitted;
    }

    // ==================== 记录 ====================

    public PageResult<RecordVO> records(int page, int size) {
        LoginUser me = SecurityUtils.getCurrentUser();
        Page<GenerateRecord> p = recordMapper.selectPage(new Page<>(page, size),
                new LambdaQueryWrapper<GenerateRecord>()
                        .eq(GenerateRecord::getUserId, me.getUserId())
                        .orderByDesc(GenerateRecord::getId));
        PageResult<RecordVO> result = new PageResult<>();
        result.setList(p.getRecords().stream().map(RecordVO::from).toList());
        result.setTotal(p.getTotal());
        result.setPage((int) p.getCurrent());
        result.setSize((int) p.getSize());
        return result;
    }

    public RecordDetailVO recordDetail(Long id) {
        LoginUser me = SecurityUtils.getCurrentUser();
        GenerateRecord record = recordMapper.selectById(id);
        if (record == null || !record.getUserId().equals(me.getUserId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "生成记录不存在");
        }
        RecordDetailVO vo = new RecordDetailVO();
        vo.setId(record.getId());
        vo.setBusinessType(record.getBusinessType());
        vo.setSubjectId(record.getSubjectId());
        vo.setQuestionCount(record.getQuestionCount());
        vo.setSuccessCount(record.getSuccessCount());
        vo.setStatus(record.getStatus());
        vo.setErrorMsg(record.getErrorMsg());
        vo.setDurationMs(record.getDurationMs());
        vo.setModel(record.getModel());
        vo.setCreatedAt(record.getCreatedAt());

        List<AiDraft> drafts = draftMapper.selectList(new LambdaQueryWrapper<AiDraft>()
                .eq(AiDraft::getRecordId, record.getId())
                .orderByAsc(AiDraft::getSeqNo));
        List<DraftQuestionDTO> questions = new ArrayList<>();
        for (AiDraft d : drafts) {
            questions.add(toDto(d, null));
        }
        vo.setQuestions(questions);
        return vo;
    }

    // ==================== 私有方法 ====================

    private Subject mustVisibleSubject(Long subjectId) {
        Subject s = subjectMapper.selectById(subjectId);
        if (s == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "学科不存在");
        }
        LoginUser me = SecurityUtils.getCurrentUser();
        if (s.getTeamId() != null && !s.getTeamId().equals(me.getTeamId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权使用其他空间的学科");
        }
        return s;
    }

    /** 知识点校验：数量 1~5、存在、可见、且必须属于所选学科 */
    private List<KnowledgePoint> validateKnowledgePoints(List<Long> kpIds, Long subjectId) {
        if (kpIds == null || kpIds.isEmpty() || kpIds.size() > 5) {
            throw new BizException(ErrorCode.PARAM_ERROR, "知识点数量需为 1~5 个");
        }
        List<KnowledgePoint> kps = knowledgePointMapper.selectBatchIds(kpIds);
        if (kps.size() != kpIds.stream().distinct().count()) {
            throw new BizException(ErrorCode.PARAM_ERROR, "存在无效的知识点");
        }
        for (KnowledgePoint kp : kps) {
            if (subjectId != null && !subjectId.equals(kp.getSubjectId())) {
                Subject s = subjectMapper.selectById(kp.getSubjectId());
                throw new BizException(ErrorCode.PARAM_ERROR,
                        "所选知识点「" + kp.getName() + "」属于学科「" + (s == null ? "未知" : s.getName())
                                + "」，与所选学科不匹配，请重新选择");
            }
            mustVisibleSubject(kp.getSubjectId());
            if (kp.getTeamId() != null && !kp.getTeamId().equals(SecurityUtils.getCurrentUser().getTeamId())) {
                throw new BizException(ErrorCode.PARAM_ERROR, "存在无效的知识点");
            }
        }
        return kps;
    }

    private Map<String, String> buildVars(Subject subject, GenerateRequest req, List<KnowledgePoint> kps) {
        Map<String, String> vars = new LinkedHashMap<>();
        vars.put("subject_name", subject.getName());
        String chapterName = "";
        if (req.getChapterId() != null) {
            Chapter chapter = chapterMapper.selectById(req.getChapterId());
            chapterName = chapter == null ? "" : chapter.getName();
        }
        vars.put("chapter_name", chapterName);
        vars.put("knowledge_points", kps.stream().map(KnowledgePoint::getName).collect(Collectors.joining("、")));
        vars.put("question_type", TYPE_CN.getOrDefault(req.getQuestionType(), req.getQuestionType()));
        vars.put("question_count", String.valueOf(req.getQuestionCount()));
        vars.put("difficulty", DIFF_CN.getOrDefault(req.getDifficulty(), req.getDifficulty()));
        vars.put("score", String.valueOf(req.getScore()));
        vars.put("extra_requirements", StringUtils.hasText(req.getExtraRequirements()) ? req.getExtraRequirements() : "");
        return vars;
    }

    private List<String> kpNames(String knowledgePointIdsJson) {
        List<Long> ids = readLongList(knowledgePointIdsJson);
        if (ids.isEmpty()) {
            return List.of();
        }
        List<KnowledgePoint> kps = knowledgePointMapper.selectBatchIds(ids);
        return kps.stream().map(KnowledgePoint::getName).toList();
    }

    private AiDraft mustOwnDraft(Long recordId, Integer seqNo, Long userId) {
        AiDraft draft = draftMapper.selectOne(new LambdaQueryWrapper<AiDraft>()
                .eq(AiDraft::getRecordId, recordId)
                .eq(AiDraft::getSeqNo, seqNo)
                .eq(AiDraft::getUserId, userId)
                .last("LIMIT 1"));
        if (draft == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "草稿题不存在");
        }
        return draft;
    }

    private void mustOwnRecord(Long recordId, Long userId) {
        GenerateRecord record = recordMapper.selectById(recordId);
        if (record == null || !record.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "生成记录不存在");
        }
    }

    /** 答案落库格式：single/judge/short → 纯文本；multiple/fill → JSON 数组文本 */
    private String toAnswerText(String type, Object answer) {
        if (answer == null) {
            return "";
        }
        if (answer instanceof String s) {
            return s;
        }
        return writeJson(answer);
    }

    /** 读取落库答案 → DTO 的 answer 结构 */
    private Object fromAnswerText(String type, String text) {
        if (text == null || text.isBlank()) {
            return type.equals("multiple") || type.equals("fill") ? List.of() : "";
        }
        if ("multiple".equals(type) || "fill".equals(type)) {
            try {
                return objectMapper.readValue(text, new TypeReference<List<String>>() {
                });
            } catch (Exception e) {
                return List.of(text);
            }
        }
        return text;
    }

    private DraftQuestionDTO toDto(AiDraft d, Object parsedAnswer) {
        DraftQuestionDTO dto = new DraftQuestionDTO();
        dto.setId(d.getId());
        dto.setSeqNo(d.getSeqNo());
        dto.setType(d.getType());
        dto.setStem(d.getStem());
        dto.setOptions(readOptions(d.getOptions()));
        dto.setAnswer(parsedAnswer != null ? parsedAnswer : fromAnswerText(d.getType(), d.getAnswer()));
        dto.setAnalysis(d.getAnalysis());
        dto.setDifficulty(d.getDifficulty());
        dto.setScore(d.getScore());
        dto.setKnowledgePointIds(readLongList(d.getKnowledgePointIds()));
        return dto;
    }

    private List<DraftQuestionDTO.OptionDTO> readOptions(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<DraftQuestionDTO.OptionDTO>>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }

    private List<Long> readLongList(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<Long>>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }

    private String writeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "JSON 序列化失败");
        }
    }
}

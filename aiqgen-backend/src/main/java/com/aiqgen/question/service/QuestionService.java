package com.aiqgen.question.service;

import com.aiqgen.auth.entity.SysUser;
import com.aiqgen.auth.entity.Team;
import com.aiqgen.auth.mapper.SysUserMapper;
import com.aiqgen.auth.mapper.TeamMapper;
import com.aiqgen.common.context.LoginUser;
import com.aiqgen.common.context.SecurityUtils;
import com.aiqgen.common.enums.ErrorCode;
import com.aiqgen.common.exception.BizException;
import com.aiqgen.common.result.PageResult;
import com.aiqgen.paper.entity.PaperQuestion;
import com.aiqgen.paper.mapper.PaperQuestionMapper;
import com.aiqgen.question.dto.QuestionOptionDTO;
import com.aiqgen.question.dto.QuestionUpdateRequest;
import com.aiqgen.question.dto.QuestionVO;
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
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 题库服务：
 * - 检索：正式题库（approved，空间内共享）/ 我的题目（含 pending/rejected）；
 * - 详情；编辑（通过后回退待审核，团队空间；个人空间保持通过）；
 * - 删除（被试卷引用禁止）；上下架；审核（通过/驳回）。
 * 多租户隔离由 MyBatis-Plus 租户插件对 question 表自动追加 team_id。
 */
@Service
@RequiredArgsConstructor
public class QuestionService {

    private final QuestionMapper questionMapper;
    private final QuestionKnowledgeMapper questionKnowledgeMapper;
    private final KnowledgePointMapper knowledgePointMapper;
    private final SubjectMapper subjectMapper;
    private final ChapterMapper chapterMapper;
    private final SysUserMapper userMapper;
    private final TeamMapper teamMapper;
    private final PaperQuestionMapper paperQuestionMapper;
    private final ObjectMapper objectMapper;

    // ==================== 检索 ====================

    /** 教师端检索：scope=all 正式题库（approved）；scope=mine 我的题目（全部状态，可筛选） */
    public PageResult<QuestionVO> search(String scope, Long subjectId, Long chapterId, List<Long> knowledgePointIds,
                                         String type, String difficulty, String status, String keyword,
                                         int page, int size) {
        LoginUser me = SecurityUtils.getCurrentUser();
        boolean mine = "mine".equals(scope);
        LambdaQueryWrapper<Question> wrapper = new LambdaQueryWrapper<Question>()
                .eq(subjectId != null, Question::getSubjectId, subjectId)
                .eq(chapterId != null, Question::getChapterId, chapterId)
                .eq(StringUtils.hasText(type), Question::getType, type)
                .eq(StringUtils.hasText(difficulty), Question::getDifficulty, difficulty)
                .like(StringUtils.hasText(keyword), Question::getStem, keyword);
        if (mine) {
            wrapper.eq(Question::getCreatorId, me.getUserId());
            wrapper.eq(StringUtils.hasText(status), Question::getStatus, status);
        } else {
            wrapper.eq(Question::getStatus, "approved");
        }
        if (knowledgePointIds != null && !knowledgePointIds.isEmpty()) {
            List<Long> ids = questionIdsByKnowledgePoints(knowledgePointIds);
            if (ids.isEmpty()) {
                return emptyPage(page, size);
            }
            wrapper.in(Question::getId, ids);
        }
        wrapper.orderByDesc(Question::getCreatedAt).orderByDesc(Question::getId);
        Page<Question> p = questionMapper.selectPage(new Page<>(page, size), wrapper);
        PageResult<QuestionVO> result = new PageResult<>();
        result.setList(toVos(p.getRecords()));
        result.setTotal(p.getTotal());
        result.setPage((int) p.getCurrent());
        result.setSize((int) p.getSize());
        return result;
    }

    /** 管理端审核列表：按状态（默认 pending；all/空=全部）+ 学科/题型/关键词 */
    public PageResult<QuestionVO> adminSearch(String status, Long subjectId, String type, String keyword,
                                              int page, int size) {
        LambdaQueryWrapper<Question> wrapper = new LambdaQueryWrapper<Question>()
                .eq(subjectId != null, Question::getSubjectId, subjectId)
                .eq(StringUtils.hasText(type), Question::getType, type)
                .like(StringUtils.hasText(keyword), Question::getStem, keyword);
        if (StringUtils.hasText(status) && !"all".equals(status)) {
            wrapper.eq(Question::getStatus, status);
        }
        wrapper.orderByDesc(Question::getCreatedAt).orderByDesc(Question::getId);
        Page<Question> p = questionMapper.selectPage(new Page<>(page, size), wrapper);
        PageResult<QuestionVO> result = new PageResult<>();
        result.setList(toVos(p.getRecords()));
        result.setTotal(p.getTotal());
        result.setPage((int) p.getCurrent());
        result.setSize((int) p.getSize());
        return result;
    }

    // ==================== 详情 ====================

    public QuestionVO detail(Long id) {
        Question q = mustFind(id);
        LoginUser me = SecurityUtils.getCurrentUser();
        boolean visible = "approved".equals(q.getStatus())
                || q.getCreatorId().equals(me.getUserId())
                || "admin".equals(me.getRole());
        if (!visible) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权查看该题目");
        }
        return toVo(q);
    }

    // ==================== 编辑 ====================

    @Transactional
    public QuestionVO update(Long id, QuestionUpdateRequest req) {
        Question q = mustFind(id);
        LoginUser me = SecurityUtils.getCurrentUser();
        checkOwnerOrAdmin(q, me);

        String type = q.getType();
        List<QuestionOptionDTO> options = req.getOptions();
        if ("single".equals(type) || "multiple".equals(type)) {
            if (options == null || options.size() < 2) {
                throw new BizException(ErrorCode.PARAM_ERROR, "单选题/多选题至少需要 2 个选项");
            }
            for (QuestionOptionDTO o : options) {
                if (o.getKey() == null || o.getKey().isBlank() || o.getText() == null || o.getText().isBlank()) {
                    throw new BizException(ErrorCode.PARAM_ERROR, "选项标识与内容不能为空");
                }
            }
        }
        String answerText = normalizeAndValidateAnswer(type, req.getAnswer(), options);

        if (req.getKnowledgePointIds() != null && !req.getKnowledgePointIds().isEmpty()) {
            validateKnowledgePoints(req.getKnowledgePointIds(), q.getSubjectId());
        }

        Question update = new Question();
        update.setId(q.getId());
        update.setStem(req.getStem());
        update.setOptions(("single".equals(type) || "multiple".equals(type)) ? writeJson(options) : null);
        update.setAnswer(answerText);
        update.setAnalysis(req.getAnalysis());
        update.setDifficulty(req.getDifficulty());
        update.setScore(req.getScore());
        questionMapper.updateById(update);

        // 知识点关联重建
        if (req.getKnowledgePointIds() != null && !req.getKnowledgePointIds().isEmpty()) {
            questionKnowledgeMapper.delete(new LambdaQueryWrapper<QuestionKnowledge>()
                    .eq(QuestionKnowledge::getQuestionId, q.getId()));
            for (Long kpId : req.getKnowledgePointIds().stream().distinct().toList()) {
                QuestionKnowledge qk = new QuestionKnowledge();
                qk.setQuestionId(q.getId());
                qk.setKnowledgePointId(kpId);
                questionKnowledgeMapper.insert(qk);
            }
        }

        // 团队空间：编辑后回退待审核（个人空间保持通过，免审核）
        if (isTeamSpace(me.getTeamId())) {
            questionMapper.update(null, new LambdaUpdateWrapper<Question>()
                    .eq(Question::getId, q.getId())
                    .set(Question::getStatus, "pending")
                    .set(Question::getReviewerId, null)
                    .set(Question::getReviewedAt, null)
                    .set(Question::getRejectReason, null));
        }
        return toVo(mustFind(q.getId()));
    }

    // ==================== 删除 ====================

    @Transactional
    public void delete(Long id) {
        Question q = mustFind(id);
        LoginUser me = SecurityUtils.getCurrentUser();
        checkOwnerOrAdmin(q, me);
        Long refs = paperQuestionMapper.selectCount(new LambdaQueryWrapper<PaperQuestion>()
                .eq(PaperQuestion::getQuestionId, id));
        if (refs > 0) {
            throw new BizException(ErrorCode.CONFLICT, "该题目已被 " + refs + " 份试卷引用，无法删除");
        }
        questionKnowledgeMapper.delete(new LambdaQueryWrapper<QuestionKnowledge>()
                .eq(QuestionKnowledge::getQuestionId, id));
        questionMapper.deleteById(id);
    }

    // ==================== 上下架 ====================

    public void updateShelf(Long id, boolean onShelf) {
        Question q = mustFind(id);
        LoginUser me = SecurityUtils.getCurrentUser();
        checkOwnerOrAdmin(q, me);
        Question update = new Question();
        update.setId(id);
        update.setOnShelf(onShelf ? 1 : 0);
        questionMapper.updateById(update);
    }

    // ==================== 审核 ====================

    @Transactional
    public void review(Long id, String decision, String reason) {
        Question q = mustFind(id);
        if (!"pending".equals(q.getStatus())) {
            throw new BizException(ErrorCode.CONFLICT, "该题目当前状态不是待审核，无法审核");
        }
        LoginUser me = SecurityUtils.getCurrentUser();
        boolean approve = "approve".equals(decision);
        if (!approve && (reason == null || reason.isBlank())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "驳回时请填写驳回原因");
        }
        questionMapper.update(null, new LambdaUpdateWrapper<Question>()
                .eq(Question::getId, q.getId())
                .set(Question::getStatus, approve ? "approved" : "rejected")
                .set(Question::getReviewerId, me.getUserId())
                .set(Question::getReviewedAt, LocalDateTime.now())
                .set(Question::getRejectReason, approve ? null : reason)
                .set(Question::getOnShelf, approve ? 1 : 0));
    }

    // ==================== 私有方法 ====================

    private Question mustFind(Long id) {
        Question q = questionMapper.selectById(id);
        if (q == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "题目不存在");
        }
        return q;
    }

    private void checkOwnerOrAdmin(Question q, LoginUser me) {
        if (!"admin".equals(me.getRole()) && !q.getCreatorId().equals(me.getUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅题目创建者或管理员可执行该操作");
        }
    }

    private boolean isTeamSpace(Long teamId) {
        Team team = teamMapper.selectById(teamId);
        return team != null && "team".equals(team.getType());
    }

    /** 知识点校验：数量 1~5、存在、必须属于题目学科 */
    private void validateKnowledgePoints(List<Long> kpIds, Long subjectId) {
        if (kpIds.size() > 5) {
            throw new BizException(ErrorCode.PARAM_ERROR, "知识点最多选择 5 个");
        }
        List<KnowledgePoint> kps = knowledgePointMapper.selectBatchIds(kpIds);
        if (kps.size() != kpIds.stream().distinct().count()) {
            throw new BizException(ErrorCode.PARAM_ERROR, "存在无效的知识点");
        }
        for (KnowledgePoint kp : kps) {
            if (!subjectId.equals(kp.getSubjectId())) {
                Subject s = subjectMapper.selectById(kp.getSubjectId());
                throw new BizException(ErrorCode.PARAM_ERROR,
                        "所选知识点「" + kp.getName() + "」属于学科「" + (s == null ? "未知" : s.getName())
                                + "」，与题目学科不匹配，请重新选择");
            }
            if (kp.getTeamId() != null && !kp.getTeamId().equals(SecurityUtils.getCurrentUser().getTeamId())) {
                throw new BizException(ErrorCode.PARAM_ERROR, "存在无效的知识点");
            }
        }
    }

    /** 校验并规范化答案文本：single/judge/short → 纯文本；multiple/fill → JSON 数组文本 */
    private String normalizeAndValidateAnswer(String type, Object answer, List<QuestionOptionDTO> options) {
        if (answer == null) {
            throw new BizException(ErrorCode.PARAM_ERROR, "答案不能为空");
        }
        Set<String> optionKeys = options == null ? Set.of()
                : options.stream().map(QuestionOptionDTO::getKey).filter(Objects::nonNull).collect(Collectors.toSet());
        switch (type) {
            case "single": {
                String s = answer instanceof String str ? str.trim() : null;
                if (s == null || s.isBlank()) {
                    throw new BizException(ErrorCode.PARAM_ERROR, "答案不能为空");
                }
                if (!optionKeys.isEmpty() && !optionKeys.contains(s)) {
                    throw new BizException(ErrorCode.PARAM_ERROR, "答案必须是选项中的一项");
                }
                return s;
            }
            case "judge": {
                String s = answer instanceof String str ? str.trim().toUpperCase() : null;
                if (!"T".equals(s) && !"F".equals(s)) {
                    throw new BizException(ErrorCode.PARAM_ERROR, "判断题答案只能为 T 或 F");
                }
                return s;
            }
            case "short": {
                String s = answer instanceof String str ? str.trim() : null;
                if (s == null || s.isBlank()) {
                    throw new BizException(ErrorCode.PARAM_ERROR, "答案不能为空");
                }
                return s;
            }
            case "multiple":
            case "fill": {
                List<String> list = new ArrayList<>();
                if (answer instanceof List<?> raw) {
                    for (Object item : raw) {
                        if (item != null && !String.valueOf(item).isBlank()) {
                            list.add(String.valueOf(item).trim());
                        }
                    }
                } else if (answer instanceof String s) {
                    for (String part : s.split("[,，、|｜]")) {
                        if (!part.isBlank()) {
                            list.add(part.trim());
                        }
                    }
                }
                if (list.isEmpty()) {
                    throw new BizException(ErrorCode.PARAM_ERROR, "答案不能为空");
                }
                if ("multiple".equals(type) && !optionKeys.isEmpty() && !optionKeys.containsAll(list)) {
                    throw new BizException(ErrorCode.PARAM_ERROR, "多选题答案必须是选项中的项");
                }
                return writeJson(list);
            }
            default:
                throw new BizException(ErrorCode.PARAM_ERROR, "不支持的题型：" + type);
        }
    }

    private List<Long> questionIdsByKnowledgePoints(List<Long> kpIds) {
        List<QuestionKnowledge> links = questionKnowledgeMapper.selectList(new LambdaQueryWrapper<QuestionKnowledge>()
                .in(QuestionKnowledge::getKnowledgePointId, kpIds));
        return links.stream().map(QuestionKnowledge::getQuestionId).distinct().toList();
    }

    private PageResult<QuestionVO> emptyPage(int page, int size) {
        PageResult<QuestionVO> result = new PageResult<>();
        result.setList(List.of());
        result.setTotal(0L);
        result.setPage(page);
        result.setSize(size);
        return result;
    }

    // ==================== VO 组装 ====================

    private List<QuestionVO> toVos(List<Question> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        List<Long> qIds = list.stream().map(Question::getId).toList();
        List<QuestionKnowledge> links = questionKnowledgeMapper.selectList(new LambdaQueryWrapper<QuestionKnowledge>()
                .in(QuestionKnowledge::getQuestionId, qIds));
        Map<Long, List<Long>> kpByQuestion = links.stream()
                .collect(Collectors.groupingBy(QuestionKnowledge::getQuestionId,
                        Collectors.mapping(QuestionKnowledge::getKnowledgePointId, Collectors.toList())));

        Set<Long> subjectIds = list.stream().map(Question::getSubjectId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> chapterIds = list.stream().map(Question::getChapterId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> creatorIds = list.stream().map(Question::getCreatorId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> kpIds = kpByQuestion.values().stream().flatMap(List::stream).collect(Collectors.toSet());

        Map<Long, String> subjectNames = new HashMap<>();
        if (!subjectIds.isEmpty()) {
            for (Subject s : subjectMapper.selectBatchIds(subjectIds)) {
                subjectNames.put(s.getId(), s.getName());
            }
        }
        Map<Long, String> chapterNames = new HashMap<>();
        if (!chapterIds.isEmpty()) {
            for (Chapter c : chapterMapper.selectBatchIds(chapterIds)) {
                chapterNames.put(c.getId(), c.getName());
            }
        }
        Map<Long, String> creatorNames = new HashMap<>();
        if (!creatorIds.isEmpty()) {
            for (SysUser u : userMapper.selectBatchIds(creatorIds)) {
                creatorNames.put(u.getId(), StringUtils.hasText(u.getRealName()) ? u.getRealName() : u.getUsername());
            }
        }
        Map<Long, String> kpNames = new HashMap<>();
        if (!kpIds.isEmpty()) {
            for (KnowledgePoint kp : knowledgePointMapper.selectBatchIds(kpIds)) {
                kpNames.put(kp.getId(), kp.getName());
            }
        }

        List<QuestionVO> result = new ArrayList<>();
        for (Question q : list) {
            QuestionVO vo = new QuestionVO();
            vo.setId(q.getId());
            vo.setSubjectId(q.getSubjectId());
            vo.setSubjectName(subjectNames.get(q.getSubjectId()));
            vo.setChapterId(q.getChapterId());
            vo.setChapterName(chapterNames.get(q.getChapterId()));
            vo.setType(q.getType());
            vo.setDifficulty(q.getDifficulty());
            vo.setScore(q.getScore());
            vo.setStem(q.getStem());
            vo.setOptions(parseOptions(q.getOptions()));
            vo.setAnswer(parseAnswer(q.getType(), q.getAnswer()));
            vo.setAnalysis(q.getAnalysis());
            vo.setSource(q.getSource());
            vo.setSourceQuestionId(q.getSourceQuestionId());
            vo.setStatus(q.getStatus());
            vo.setOnShelf(q.getOnShelf());
            vo.setCreatorId(q.getCreatorId());
            vo.setCreatorName(creatorNames.get(q.getCreatorId()));
            vo.setReviewerId(q.getReviewerId());
            vo.setReviewedAt(q.getReviewedAt());
            vo.setRejectReason(q.getRejectReason());
            List<Long> kpList = kpByQuestion.getOrDefault(q.getId(), List.of());
            vo.setKnowledgePointIds(kpList);
            vo.setKnowledgePointNames(kpList.stream().map(kpNames::get).filter(Objects::nonNull).toList());
            vo.setCreatedAt(q.getCreatedAt());
            vo.setUpdatedAt(q.getUpdatedAt());
            result.add(vo);
        }
        return result;
    }

    private QuestionVO toVo(Question q) {
        return toVos(List.of(q)).get(0);
    }

    private List<Map<String, String>> parseOptions(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<Map<String, String>>>() {
            });
        } catch (Exception e) {
            return List.of();
        }
    }

    private Object parseAnswer(String type, String text) {
        if (!StringUtils.hasText(text)) {
            return ("multiple".equals(type) || "fill".equals(type)) ? List.of() : "";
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

    private String writeJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "JSON 序列化失败");
        }
    }
}

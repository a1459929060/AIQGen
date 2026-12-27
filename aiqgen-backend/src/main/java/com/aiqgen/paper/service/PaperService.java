package com.aiqgen.paper.service;

import com.aiqgen.auth.entity.SysUser;
import com.aiqgen.auth.mapper.SysUserMapper;
import com.aiqgen.common.context.LoginUser;
import com.aiqgen.common.context.SecurityUtils;
import com.aiqgen.common.enums.ErrorCode;
import com.aiqgen.common.exception.BizException;
import com.aiqgen.common.result.PageResult;
import com.aiqgen.paper.dto.*;
import com.aiqgen.paper.entity.Paper;
import com.aiqgen.paper.entity.PaperQuestion;
import com.aiqgen.paper.mapper.PaperMapper;
import com.aiqgen.paper.mapper.PaperQuestionMapper;
import com.aiqgen.question.entity.Question;
import com.aiqgen.question.entity.QuestionKnowledge;
import com.aiqgen.question.mapper.QuestionKnowledgeMapper;
import com.aiqgen.question.mapper.QuestionMapper;
import com.aiqgen.subject.entity.KnowledgePoint;
import com.aiqgen.subject.entity.Subject;
import com.aiqgen.subject.mapper.KnowledgePointMapper;
import com.aiqgen.subject.mapper.SubjectMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 试卷服务：
 * - 手动组卷 / 条件自动组卷（总分、题型分布、难度比例、知识点范围、题池不足弹性借用）；
 * - 试卷题目保存题目快照（题库变动不影响已组试卷）；
 * - 列表 / 详情 / 排序与分值调整 / 发布 / 删除。
 * 多租户：paper 表由租户插件自动追加 team_id。
 */
@Service
@RequiredArgsConstructor
public class PaperService {

    private static final Map<String, String> TYPE_CN = Map.of(
            "single", "单选题", "multiple", "多选题", "judge", "判断题", "fill", "填空题", "short", "简答题");
    private static final Map<String, String> DIFF_CN = Map.of(
            "easy", "容易", "medium", "中等", "hard", "困难");
    private static final List<String> DIFFS = List.of("easy", "medium", "hard");
    private static final Map<String, Integer> DEFAULT_RATIO = Map.of("easy", 30, "medium", 50, "hard", 20);

    private final PaperMapper paperMapper;
    private final PaperQuestionMapper paperQuestionMapper;
    private final QuestionMapper questionMapper;
    private final QuestionKnowledgeMapper questionKnowledgeMapper;
    private final KnowledgePointMapper knowledgePointMapper;
    private final SubjectMapper subjectMapper;
    private final SysUserMapper userMapper;
    private final ObjectMapper objectMapper;

    // ==================== 手动组卷 ====================

    @Transactional
    public PaperDetailVO createManual(PaperCreateRequest req) {
        LoginUser me = SecurityUtils.getCurrentUser();
        List<Long> ids = req.getQuestionIds().stream().distinct().toList();
        if (ids.size() != req.getQuestionIds().size()) {
            throw new BizException(ErrorCode.PARAM_ERROR, "同一题目不能重复加入试卷");
        }
        List<Question> found = questionMapper.selectBatchIds(ids);
        if (found.size() != ids.size()) {
            throw new BizException(ErrorCode.NOT_FOUND, "存在无效的题目");
        }
        Map<Long, Question> byId = found.stream().collect(Collectors.toMap(Question::getId, q -> q));
        List<Question> ordered = ids.stream().map(byId::get).toList();
        for (Question q : ordered) {
            assertSelectable(q);
        }
        List<BigDecimal> scores = ordered.stream().map(Question::getScore).toList();
        return doCreate(req.getTitle(), req.getDescription(), ordered, scores, me);
    }

    // ==================== 条件自动组卷 ====================

    @Transactional
    public AutoPaperResult autoCreate(AutoPaperRequest req) {
        LoginUser me = SecurityUtils.getCurrentUser();

        // 学科可见性
        Subject subject = subjectMapper.selectById(req.getSubjectId());
        if (subject == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "学科不存在");
        }
        if (subject.getTeamId() != null && !subject.getTeamId().equals(me.getTeamId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权使用其他空间的学科");
        }
        // 知识点范围校验
        List<Long> kpIds = req.getKnowledgePointIds() == null ? List.of()
                : req.getKnowledgePointIds().stream().distinct().toList();
        if (!kpIds.isEmpty()) {
            List<KnowledgePoint> kps = knowledgePointMapper.selectBatchIds(kpIds);
            if (kps.size() != kpIds.size()) {
                throw new BizException(ErrorCode.PARAM_ERROR, "存在无效的知识点");
            }
            for (KnowledgePoint kp : kps) {
                if (!kp.getSubjectId().equals(req.getSubjectId())) {
                    throw new BizException(ErrorCode.PARAM_ERROR, "知识点「" + kp.getName() + "」不属于所选学科");
                }
                if (kp.getTeamId() != null && !kp.getTeamId().equals(me.getTeamId())) {
                    throw new BizException(ErrorCode.PARAM_ERROR, "存在无效的知识点");
                }
            }
        }
        // 难度比例
        Map<String, Integer> ratio = normalizeRatio(req.getDifficultyRatio());

        // 题型板块校验
        Set<String> seenTypes = new HashSet<>();
        for (AutoPaperRequest.Section s : req.getSections()) {
            if (!TYPE_CN.containsKey(s.getType())) {
                throw new BizException(ErrorCode.PARAM_ERROR, "题型取值不合法：" + s.getType());
            }
            if (!seenTypes.add(s.getType())) {
                throw new BizException(ErrorCode.PARAM_ERROR, "同一题型不能重复配置板块：" + TYPE_CN.get(s.getType()));
            }
        }

        // 候选知识点范围 → 题目 id 集合
        List<Long> kpQuestionIds = null;
        if (!kpIds.isEmpty()) {
            kpQuestionIds = questionKnowledgeMapper.selectList(new LambdaQueryWrapper<QuestionKnowledge>()
                            .in(QuestionKnowledge::getKnowledgePointId, kpIds))
                    .stream().map(QuestionKnowledge::getQuestionId).distinct().toList();
        }

        Random random = new Random();
        Set<Long> pickedIds = new HashSet<>();
        List<Question> selected = new ArrayList<>();
        List<BigDecimal> selectedScores = new ArrayList<>();
        List<String> notes = new ArrayList<>();

        for (AutoPaperRequest.Section section : req.getSections()) {
            Map<String, Integer> need = allocate(section.getCount(), ratio);
            int remaining = section.getCount();

            // 按难度比例抽取
            for (String diff : DIFFS) {
                int want = need.getOrDefault(diff, 0);
                if (want <= 0) continue;
                List<Question> pool = candidates(req, section.getType(), diff, kpQuestionIds, pickedIds);
                Collections.shuffle(pool, random);
                int take = Math.min(want, pool.size());
                for (int i = 0; i < take; i++) {
                    Question q = pool.get(i);
                    selected.add(q);
                    selectedScores.add(section.getScore());
                    pickedIds.add(q.getId());
                    remaining--;
                }
                if (take < want) {
                    notes.add("「" + TYPE_CN.get(section.getType()) + "」" + DIFF_CN.get(diff)
                            + "难度题目池不足（需要 " + want + " 道，可用 " + pool.size() + " 道），已尝试从其他难度补充");
                }
            }
            // 弹性借用：其他难度补足
            if (remaining > 0) {
                for (String diff : DIFFS) {
                    if (remaining <= 0) break;
                    List<Question> pool = candidates(req, section.getType(), diff, kpQuestionIds, pickedIds);
                    Collections.shuffle(pool, random);
                    int take = Math.min(remaining, pool.size());
                    for (int i = 0; i < take; i++) {
                        Question q = pool.get(i);
                        selected.add(q);
                        selectedScores.add(section.getScore());
                        pickedIds.add(q.getId());
                        remaining--;
                    }
                }
                if (remaining > 0) {
                    notes.add("「" + TYPE_CN.get(section.getType()) + "」题池不足，还差 " + remaining
                            + " 道（可放宽知识点范围、调整难度比例或减少题目数量）");
                }
            }
        }

        if (selected.isEmpty()) {
            String detail = notes.isEmpty() ? "" : "：" + String.join("；", notes);
            throw new BizException(ErrorCode.CONFLICT, "符合条件的题目不足，无法组卷" + detail);
        }

        AutoPaperResult result = new AutoPaperResult();
        result.setPaper(doCreate(req.getTitle(), req.getDescription(), selected, selectedScores, me));
        result.setNotes(notes);
        return result;
    }

    /** 按比例分配各难度目标题数（最大余数法，保证合计 = count） */
    private Map<String, Integer> allocate(int count, Map<String, Integer> ratio) {
        Map<String, Integer> result = new LinkedHashMap<>();
        double[] frac = new double[DIFFS.size()];
        int assigned = 0;
        for (int i = 0; i < DIFFS.size(); i++) {
            String diff = DIFFS.get(i);
            int pct = ratio.getOrDefault(diff, 0);
            double exact = count * pct / 100.0;
            int base = (int) Math.floor(exact);
            result.put(diff, base);
            frac[i] = exact - base;
            assigned += base;
        }
        while (assigned < count) {
            int best = -1;
            for (int i = 0; i < frac.length; i++) {
                if (frac[i] < 0) continue;
                if (best < 0 || frac[i] > frac[best]) best = i;
            }
            if (best < 0) break;
            String diff = DIFFS.get(best);
            result.merge(diff, 1, Integer::sum);
            frac[best] = -1;
            assigned++;
        }
        return result;
    }

    private Map<String, Integer> normalizeRatio(Map<String, Integer> ratio) {
        if (ratio == null || ratio.isEmpty()) {
            return DEFAULT_RATIO;
        }
        Map<String, Integer> result = new LinkedHashMap<>();
        for (String diff : DIFFS) {
            Integer v = ratio.getOrDefault(diff, 0);
            if (v == null || v < 0) {
                throw new BizException(ErrorCode.PARAM_ERROR, "难度比例取值不合法");
            }
            result.put(diff, v);
        }
        for (String key : ratio.keySet()) {
            if (!DIFFS.contains(key)) {
                throw new BizException(ErrorCode.PARAM_ERROR, "难度比例仅支持 easy/medium/hard");
            }
        }
        int sum = result.values().stream().mapToInt(Integer::intValue).sum();
        if (sum != 100) {
            throw new BizException(ErrorCode.PARAM_ERROR, "难度比例之和必须为 100，当前为 " + sum);
        }
        return result;
    }

    /** 候选题目：已通过 + 上架 + 同学科 + 同题型 + 同难度 + 未抽取 + 知识点范围 + 章节范围 */
    private List<Question> candidates(AutoPaperRequest req, String type, String difficulty,
                                     List<Long> kpQuestionIds, Set<Long> pickedIds) {
        LambdaQueryWrapper<Question> wrapper = new LambdaQueryWrapper<Question>()
                .eq(Question::getSubjectId, req.getSubjectId())
                .eq(Question::getStatus, "approved")
                .eq(Question::getOnShelf, 1)
                .eq(Question::getType, type)
                .eq(Question::getDifficulty, difficulty)
                .eq(req.getChapterId() != null, Question::getChapterId, req.getChapterId())
                .notIn(!pickedIds.isEmpty(), Question::getId, pickedIds);
        if (kpQuestionIds != null) {
            if (kpQuestionIds.isEmpty()) {
                return List.of();
            }
            wrapper.in(Question::getId, kpQuestionIds);
        }
        return questionMapper.selectList(wrapper);
    }

    // ==================== 通用创建 ====================

    private PaperDetailVO doCreate(String title, String description, List<Question> questions,
                                   List<BigDecimal> scores, LoginUser me) {
        BigDecimal total = scores.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        Paper paper = new Paper();
        paper.setTeamId(me.getTeamId());
        paper.setTitle(title);
        paper.setDescription(description);
        paper.setTotalScore(total);
        paper.setStatus("draft");
        paper.setCreatorId(me.getUserId());
        paperMapper.insert(paper);

        for (int i = 0; i < questions.size(); i++) {
            Question q = questions.get(i);
            PaperQuestion pq = new PaperQuestion();
            pq.setPaperId(paper.getId());
            pq.setQuestionId(q.getId());
            pq.setSort(i + 1);
            pq.setScore(scores.get(i));
            pq.setSnapshot(snapshotJson(q));
            paperQuestionMapper.insert(pq);
        }
        return detail(paper.getId());
    }

    private void assertSelectable(Question q) {
        if (!"approved".equals(q.getStatus())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "题目「" + q.getId() + "」尚未审核通过，不能组卷");
        }
        if (q.getOnShelf() == null || q.getOnShelf() != 1) {
            throw new BizException(ErrorCode.PARAM_ERROR, "题目「" + q.getId() + "」已下架，不能组卷");
        }
    }

    // ==================== 查询 ====================

    public PageResult<PaperVO> list(String keyword, String status, int page, int size) {
        LambdaQueryWrapper<Paper> wrapper = new LambdaQueryWrapper<Paper>()
                .like(StringUtils.hasText(keyword), Paper::getTitle, keyword)
                .eq(StringUtils.hasText(status), Paper::getStatus, status)
                .orderByDesc(Paper::getCreatedAt)
                .orderByDesc(Paper::getId);
        Page<Paper> p = paperMapper.selectPage(new Page<>(page, size), wrapper);

        Set<Long> creatorIds = p.getRecords().stream().map(Paper::getCreatorId).collect(Collectors.toSet());
        Map<Long, String> creatorNames = new HashMap<>();
        if (!creatorIds.isEmpty()) {
            for (SysUser u : userMapper.selectBatchIds(creatorIds)) {
                creatorNames.put(u.getId(), StringUtils.hasText(u.getRealName()) ? u.getRealName() : u.getUsername());
            }
        }
        List<PaperVO> list = new ArrayList<>();
        for (Paper paper : p.getRecords()) {
            PaperVO vo = PaperVO.from(paper);
            vo.setCreatorName(creatorNames.get(paper.getCreatorId()));
            vo.setQuestionCount(Math.toIntExact(paperQuestionMapper.selectCount(
                    new LambdaQueryWrapper<PaperQuestion>().eq(PaperQuestion::getPaperId, paper.getId()))));
            list.add(vo);
        }
        PageResult<PaperVO> result = new PageResult<>();
        result.setList(list);
        result.setTotal(p.getTotal());
        result.setPage((int) p.getCurrent());
        result.setSize((int) p.getSize());
        return result;
    }

    public PaperDetailVO detail(Long id) {
        Paper paper = mustFind(id);
        return toDetail(paper);
    }

    private PaperDetailVO toDetail(Paper paper) {
        PaperDetailVO vo = new PaperDetailVO();
        vo.setId(paper.getId());
        vo.setTitle(paper.getTitle());
        vo.setDescription(paper.getDescription());
        vo.setTotalScore(paper.getTotalScore());
        vo.setStatus(paper.getStatus());
        vo.setCreatorId(paper.getCreatorId());
        vo.setCreatedAt(paper.getCreatedAt());
        vo.setUpdatedAt(paper.getUpdatedAt());
        SysUser creator = userMapper.selectById(paper.getCreatorId());
        vo.setCreatorName(creator == null ? null
                : (StringUtils.hasText(creator.getRealName()) ? creator.getRealName() : creator.getUsername()));

        List<PaperQuestion> items = paperQuestionMapper.selectList(new LambdaQueryWrapper<PaperQuestion>()
                .eq(PaperQuestion::getPaperId, paper.getId())
                .orderByAsc(PaperQuestion::getSort)
                .orderByAsc(PaperQuestion::getId));
        List<PaperQuestionVO> questions = new ArrayList<>();
        for (PaperQuestion item : items) {
            questions.add(fromSnapshot(item));
        }
        vo.setQuestions(questions);
        vo.setQuestionCount(questions.size());
        return vo;
    }

    // ==================== 修改 / 状态 / 删除 ====================

    @Transactional
    public PaperDetailVO update(Long id, PaperUpdateRequest req) {
        Paper paper = mustOwnPaper(id);
        LoginUser me = SecurityUtils.getCurrentUser();

        if (req.getTitle() != null) {
            if (!StringUtils.hasText(req.getTitle())) {
                throw new BizException(ErrorCode.PARAM_ERROR, "试卷标题不能为空");
            }
            Paper update = new Paper();
            update.setId(paper.getId());
            update.setTitle(req.getTitle().trim());
            paperMapper.updateById(update);
        }
        if (req.getDescription() != null) {
            Paper update = new Paper();
            update.setId(paper.getId());
            update.setDescription(req.getDescription());
            paperMapper.updateById(update);
        }

        if (req.getItems() != null && !req.getItems().isEmpty()) {
            List<PaperQuestion> existing = paperQuestionMapper.selectList(new LambdaQueryWrapper<PaperQuestion>()
                    .eq(PaperQuestion::getPaperId, paper.getId()));
            Map<Long, PaperQuestion> byQuestion = existing.stream()
                    .collect(Collectors.toMap(PaperQuestion::getQuestionId, pq -> pq));
            List<PaperUpdateRequest.Item> items = req.getItems();
            if (items.size() != existing.size()
                    || items.stream().map(PaperUpdateRequest.Item::getQuestionId).distinct().count() != items.size()) {
                throw new BizException(ErrorCode.PARAM_ERROR, "题目列表与试卷现有题目不一致（仅支持调整顺序与分值）");
            }
            for (PaperUpdateRequest.Item item : items) {
                if (!byQuestion.containsKey(item.getQuestionId())) {
                    throw new BizException(ErrorCode.PARAM_ERROR, "题目列表与试卷现有题目不一致");
                }
            }
            // 两阶段更新排序，避免 (paper_id, sort) 唯一键临时冲突
            for (int i = 0; i < items.size(); i++) {
                PaperQuestion pq = byQuestion.get(items.get(i).getQuestionId());
                PaperQuestion temp = new PaperQuestion();
                temp.setId(pq.getId());
                temp.setSort(-(i + 1));
                paperQuestionMapper.updateById(temp);
            }
            BigDecimal total = BigDecimal.ZERO;
            for (int i = 0; i < items.size(); i++) {
                PaperUpdateRequest.Item item = items.get(i);
                PaperQuestion pq = byQuestion.get(item.getQuestionId());
                PaperQuestion update = new PaperQuestion();
                update.setId(pq.getId());
                update.setSort(i + 1);
                update.setScore(item.getScore());
                paperQuestionMapper.updateById(update);
                total = total.add(item.getScore());
            }
            Paper update = new Paper();
            update.setId(paper.getId());
            update.setTotalScore(total);
            paperMapper.updateById(update);
        }
        return detail(paper.getId());
    }

    public PaperDetailVO updateStatus(Long id, String status) {
        mustOwnPaper(id);
        if (!"draft".equals(status) && !"published".equals(status)) {
            throw new BizException(ErrorCode.PARAM_ERROR, "状态仅支持 draft 或 published");
        }
        Paper update = new Paper();
        update.setId(id);
        update.setStatus(status);
        paperMapper.updateById(update);
        return detail(id);
    }

    @Transactional
    public void delete(Long id) {
        mustOwnPaper(id);
        paperQuestionMapper.delete(new LambdaQueryWrapper<PaperQuestion>().eq(PaperQuestion::getPaperId, id));
        paperMapper.deleteById(id);
    }

    // ==================== 快照 ====================

    private String snapshotJson(Question q) {
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("questionId", q.getId());
        snap.put("type", q.getType());
        snap.put("difficulty", q.getDifficulty());
        snap.put("stem", q.getStem());
        snap.put("options", parseOptions(q.getOptions()));
        snap.put("answer", parseAnswer(q.getType(), q.getAnswer()));
        snap.put("analysis", q.getAnalysis());
        snap.put("knowledgePointNames", knowledgePointNames(q.getId()));
        try {
            return objectMapper.writeValueAsString(snap);
        } catch (Exception e) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "快照序列化失败");
        }
    }

    private PaperQuestionVO fromSnapshot(PaperQuestion pq) {
        PaperQuestionVO vo = new PaperQuestionVO();
        vo.setId(pq.getId());
        vo.setQuestionId(pq.getQuestionId());
        vo.setSort(pq.getSort());
        vo.setScore(pq.getScore());
        try {
            JsonNode n = objectMapper.readTree(pq.getSnapshot() == null ? "{}" : pq.getSnapshot());
            vo.setType(n.path("type").asText(null));
            vo.setDifficulty(n.path("difficulty").asText(null));
            vo.setStem(n.path("stem").asText(""));
            JsonNode opts = n.get("options");
            vo.setOptions(opts != null && opts.isArray()
                    ? objectMapper.convertValue(opts, new TypeReference<List<Map<String, String>>>() {
            }) : List.of());
            JsonNode ans = n.get("answer");
            if (ans == null || ans.isNull()) {
                vo.setAnswer("multiple".equals(vo.getType()) || "fill".equals(vo.getType()) ? List.of() : "");
            } else if (ans.isArray()) {
                vo.setAnswer(objectMapper.convertValue(ans, new TypeReference<List<String>>() {
                }));
            } else {
                vo.setAnswer(ans.asText());
            }
            vo.setAnalysis(n.path("analysis").isTextual() ? n.path("analysis").asText() : null);
            JsonNode kps = n.get("knowledgePointNames");
            vo.setKnowledgePointNames(kps != null && kps.isArray()
                    ? objectMapper.convertValue(kps, new TypeReference<List<String>>() {
            }) : List.of());
        } catch (Exception e) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "试卷快照解析失败");
        }
        return vo;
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

    private List<String> knowledgePointNames(Long questionId) {
        List<QuestionKnowledge> links = questionKnowledgeMapper.selectList(new LambdaQueryWrapper<QuestionKnowledge>()
                .eq(QuestionKnowledge::getQuestionId, questionId));
        if (links.isEmpty()) {
            return List.of();
        }
        List<Long> ids = links.stream().map(QuestionKnowledge::getKnowledgePointId).distinct().toList();
        return knowledgePointMapper.selectBatchIds(ids).stream().map(KnowledgePoint::getName).toList();
    }

    // ==================== 权限/查找 ====================

    private Paper mustFind(Long id) {
        Paper paper = paperMapper.selectById(id);
        if (paper == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "试卷不存在");
        }
        return paper;
    }

    private Paper mustOwnPaper(Long id) {
        Paper paper = mustFind(id);
        LoginUser me = SecurityUtils.getCurrentUser();
        if (!"admin".equals(me.getRole()) && !paper.getCreatorId().equals(me.getUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅试卷创建者或管理员可执行该操作");
        }
        return paper;
    }
}

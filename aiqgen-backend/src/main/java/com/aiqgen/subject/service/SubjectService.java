package com.aiqgen.subject.service;

import com.aiqgen.common.context.LoginUser;
import com.aiqgen.common.context.SecurityUtils;
import com.aiqgen.common.enums.ErrorCode;
import com.aiqgen.common.exception.BizException;
import com.aiqgen.question.entity.QuestionKnowledge;
import com.aiqgen.question.mapper.QuestionKnowledgeMapper;
import com.aiqgen.subject.dto.*;
import com.aiqgen.subject.entity.Chapter;
import com.aiqgen.subject.entity.KnowledgePoint;
import com.aiqgen.subject.entity.Subject;
import com.aiqgen.subject.mapper.ChapterMapper;
import com.aiqgen.subject.mapper.KnowledgePointMapper;
import com.aiqgen.subject.mapper.SubjectMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 分类体系服务：
 * - 教师端：树浏览（平台公共 + 空间私有合并）、知识点检索；
 * - 管理端：空间私有学科/章节/知识点三级 CRUD（平台公共数据只读，归属校验，删除保护）。
 */
@Service
@RequiredArgsConstructor
public class SubjectService {

    private final SubjectMapper subjectMapper;
    private final ChapterMapper chapterMapper;
    private final KnowledgePointMapper knowledgePointMapper;
    private final QuestionKnowledgeMapper questionKnowledgeMapper;

    // ==================== 教师端 ====================

    /** 学科树：平台公共（enabled） + 本空间私有（enabled），按 sort 排序 */
    public List<SubjectNode> getTree() {
        Long teamId = SecurityUtils.getCurrentUser().getTeamId();
        List<Subject> subjects = subjectMapper.selectList(new LambdaQueryWrapper<Subject>()
                .eq(Subject::getEnabled, 1)
                .and(w -> w.isNull(Subject::getTeamId).or().eq(Subject::getTeamId, teamId))
                .orderByAsc(Subject::getSort)
                .orderByAsc(Subject::getId));
        if (subjects.isEmpty()) {
            return List.of();
        }
        List<Long> subjectIds = subjects.stream().map(Subject::getId).toList();
        List<Chapter> chapters = chapterMapper.selectList(new LambdaQueryWrapper<Chapter>()
                .in(Chapter::getSubjectId, subjectIds)
                .orderByAsc(Chapter::getSort)
                .orderByAsc(Chapter::getId));
        List<KnowledgePoint> kps = knowledgePointMapper.selectList(new LambdaQueryWrapper<KnowledgePoint>()
                .in(KnowledgePoint::getSubjectId, subjectIds)
                .orderByAsc(KnowledgePoint::getSort)
                .orderByAsc(KnowledgePoint::getId));

        Map<Long, List<KnowledgePoint>> kpsByChapter = kps.stream()
                .collect(Collectors.groupingBy(KnowledgePoint::getChapterId));
        Map<Long, List<Chapter>> chaptersBySubject = chapters.stream()
                .collect(Collectors.groupingBy(Chapter::getSubjectId));

        List<SubjectNode> result = new ArrayList<>();
        for (Subject s : subjects) {
            SubjectNode sn = new SubjectNode();
            sn.setId(s.getId());
            sn.setName(s.getName());
            sn.setCode(s.getCode());
            sn.setScope(s.getTeamId() == null ? "platform" : "private");
            for (Chapter c : chaptersBySubject.getOrDefault(s.getId(), List.of())) {
                ChapterNode cn = new ChapterNode();
                cn.setId(c.getId());
                cn.setName(c.getName());
                for (KnowledgePoint kp : kpsByChapter.getOrDefault(c.getId(), List.of())) {
                    KnowledgePointNode kn = new KnowledgePointNode();
                    kn.setId(kp.getId());
                    kn.setName(kp.getName());
                    kn.setDescription(kp.getDescription());
                    cn.getKnowledgePoints().add(kn);
                }
                sn.getChapters().add(cn);
            }
            result.add(sn);
        }
        return result;
    }

    /** 知识点检索（出题用）：限定可见学科（平台公共 + 本空间） */
    public List<KnowledgePointVO> listKnowledgePoints(Long subjectId, Long chapterId, String keyword) {
        List<Long> visibleSubjectIds = visibleSubjectIds();
        if (visibleSubjectIds.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<KnowledgePoint> wrapper = new LambdaQueryWrapper<KnowledgePoint>()
                .in(KnowledgePoint::getSubjectId, visibleSubjectIds)
                .eq(subjectId != null, KnowledgePoint::getSubjectId, subjectId)
                .eq(chapterId != null, KnowledgePoint::getChapterId, chapterId)
                .like(StringUtils.hasText(keyword), KnowledgePoint::getName, keyword)
                .orderByAsc(KnowledgePoint::getSort)
                .orderByAsc(KnowledgePoint::getId);
        return knowledgePointMapper.selectList(wrapper).stream().map(KnowledgePointVO::from).toList();
    }

    // ==================== 管理端 ====================

    /** 学科列表：本空间私有 + 平台公共（公共标记只读） */
    public List<SubjectAdminVO> listAdminSubjects() {
        Long teamId = SecurityUtils.getCurrentUser().getTeamId();
        List<Subject> subjects = subjectMapper.selectList(new LambdaQueryWrapper<Subject>()
                .and(w -> w.isNull(Subject::getTeamId).or().eq(Subject::getTeamId, teamId))
                .orderByAsc(Subject::getSort)
                .orderByAsc(Subject::getId));
        return subjects.stream().map(SubjectAdminVO::from).toList();
    }

    public SubjectAdminVO createSubject(SubjectUpsertRequest req) {
        Long teamId = SecurityUtils.getCurrentUser().getTeamId();
        Subject s = new Subject();
        s.setTeamId(teamId);
        s.setName(req.getName());
        s.setCode(req.getCode());
        s.setSort(req.getSort() == null ? 0 : req.getSort());
        s.setEnabled(Boolean.TRUE.equals(req.getEnabled()) ? 1 : 0);
        subjectMapper.insert(s);
        return SubjectAdminVO.from(s);
    }

    public void updateSubject(Long id, SubjectUpsertRequest req) {
        Subject s = mustOwnSubject(id);
        Subject update = new Subject();
        update.setId(s.getId());
        update.setName(req.getName());
        update.setCode(req.getCode());
        update.setSort(req.getSort() == null ? 0 : req.getSort());
        update.setEnabled(Boolean.TRUE.equals(req.getEnabled()) ? 1 : 0);
        subjectMapper.updateById(update);
    }

    public void deleteSubject(Long id) {
        Subject s = mustOwnSubject(id);
        Long chapterCount = chapterMapper.selectCount(new LambdaQueryWrapper<Chapter>()
                .eq(Chapter::getSubjectId, s.getId()));
        if (chapterCount > 0) {
            throw new BizException(ErrorCode.CONFLICT, "该学科下存在章节，请先删除章节");
        }
        subjectMapper.deleteById(s.getId());
    }

    /** 章节列表（按学科），公共学科下的章节标记 platform */
    public List<ChapterAdminVO> listAdminChapters(Long subjectId) {
        Subject s = mustVisibleSubject(subjectId);
        String scope = s.getTeamId() == null ? "platform" : "private";
        List<Chapter> chapters = chapterMapper.selectList(new LambdaQueryWrapper<Chapter>()
                .eq(Chapter::getSubjectId, subjectId)
                .orderByAsc(Chapter::getSort)
                .orderByAsc(Chapter::getId));
        return chapters.stream()
                .map(c -> ChapterAdminVO.of(c.getId(), c.getSubjectId(), c.getName(), c.getSort(), scope))
                .toList();
    }

    public ChapterAdminVO createChapter(ChapterUpsertRequest req) {
        Subject s = mustOwnSubject(req.getSubjectId());
        Chapter c = new Chapter();
        c.setSubjectId(s.getId());
        c.setName(req.getName());
        c.setSort(req.getSort() == null ? 0 : req.getSort());
        chapterMapper.insert(c);
        return ChapterAdminVO.of(c.getId(), c.getSubjectId(), c.getName(), c.getSort(), "private");
    }

    public void updateChapter(Long id, ChapterUpsertRequest req) {
        Chapter c = chapterMapper.selectById(id);
        if (c == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "章节不存在");
        }
        mustOwnSubject(c.getSubjectId());
        // 不允许把章节移动到其他学科（保持归属稳定）
        if (req.getSubjectId() != null && !req.getSubjectId().equals(c.getSubjectId())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "不允许修改章节所属学科");
        }
        Chapter update = new Chapter();
        update.setId(c.getId());
        update.setName(req.getName());
        update.setSort(req.getSort() == null ? 0 : req.getSort());
        chapterMapper.updateById(update);
    }

    public void deleteChapter(Long id) {
        Chapter c = chapterMapper.selectById(id);
        if (c == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "章节不存在");
        }
        mustOwnSubject(c.getSubjectId());
        Long kpCount = knowledgePointMapper.selectCount(new LambdaQueryWrapper<KnowledgePoint>()
                .eq(KnowledgePoint::getChapterId, c.getId()));
        if (kpCount > 0) {
            throw new BizException(ErrorCode.CONFLICT, "该章节下存在知识点，请先删除知识点");
        }
        chapterMapper.deleteById(c.getId());
    }

    /** 知识点列表（按章节/学科，至少提供一个筛选条件） */
    public List<KnowledgePointAdminVO> listAdminKnowledgePoints(Long chapterId, Long subjectId) {
        if (chapterId == null && subjectId == null) {
            throw new BizException(ErrorCode.PARAM_ERROR, "chapterId 与 subjectId 至少提供一个");
        }
        String scope;
        if (chapterId != null) {
            Chapter c = chapterMapper.selectById(chapterId);
            if (c == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "章节不存在");
            }
            Subject s = mustVisibleSubject(c.getSubjectId());
            scope = s.getTeamId() == null ? "platform" : "private";
        } else {
            Subject s = mustVisibleSubject(subjectId);
            scope = s.getTeamId() == null ? "platform" : "private";
        }
        List<KnowledgePoint> kps = knowledgePointMapper.selectList(new LambdaQueryWrapper<KnowledgePoint>()
                .eq(chapterId != null, KnowledgePoint::getChapterId, chapterId)
                .eq(chapterId == null && subjectId != null, KnowledgePoint::getSubjectId, subjectId)
                .orderByAsc(KnowledgePoint::getSort)
                .orderByAsc(KnowledgePoint::getId));
        return kps.stream().map(kp -> KnowledgePointAdminVO.from(kp, scope)).toList();
    }

    public KnowledgePointAdminVO createKnowledgePoint(KnowledgePointUpsertRequest req) {
        Chapter c = chapterMapper.selectById(req.getChapterId());
        if (c == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "所属章节不存在");
        }
        mustOwnSubject(c.getSubjectId());
        KnowledgePoint kp = new KnowledgePoint();
        kp.setChapterId(c.getId());
        kp.setSubjectId(c.getSubjectId());
        kp.setName(req.getName());
        kp.setDescription(req.getDescription());
        kp.setSort(req.getSort() == null ? 0 : req.getSort());
        knowledgePointMapper.insert(kp);
        return KnowledgePointAdminVO.from(kp, "private");
    }

    public void updateKnowledgePoint(Long id, KnowledgePointUpsertRequest req) {
        KnowledgePoint kp = knowledgePointMapper.selectById(id);
        if (kp == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "知识点不存在");
        }
        Chapter c = chapterMapper.selectById(kp.getChapterId());
        if (c == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "所属章节不存在");
        }
        mustOwnSubject(c.getSubjectId());
        KnowledgePoint update = new KnowledgePoint();
        update.setId(kp.getId());
        update.setName(req.getName());
        update.setDescription(req.getDescription());
        update.setSort(req.getSort() == null ? 0 : req.getSort());
        knowledgePointMapper.updateById(update);
    }

    public void deleteKnowledgePoint(Long id) {
        KnowledgePoint kp = knowledgePointMapper.selectById(id);
        if (kp == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "知识点不存在");
        }
        Chapter c = chapterMapper.selectById(kp.getChapterId());
        if (c != null) {
            mustOwnSubject(c.getSubjectId());
        }
        Long refCount = questionKnowledgeMapper.selectCount(new LambdaQueryWrapper<QuestionKnowledge>()
                .eq(QuestionKnowledge::getKnowledgePointId, kp.getId()));
        if (refCount > 0) {
            throw new BizException(ErrorCode.CONFLICT, "该知识点已被 " + refCount + " 道试题引用，无法删除");
        }
        knowledgePointMapper.deleteById(kp.getId());
    }

    // ==================== 私有方法 ====================

    /** 可见学科 id：平台公共（含停用？树接口只取启用，管理端列表取全部可见）+ 本空间 */
    private List<Long> visibleSubjectIds() {
        Long teamId = SecurityUtils.getCurrentUser().getTeamId();
        List<Subject> subjects = subjectMapper.selectList(new LambdaQueryWrapper<Subject>()
                .select(Subject::getId)
                .and(w -> w.isNull(Subject::getTeamId).or().eq(Subject::getTeamId, teamId)));
        return subjects.stream().map(Subject::getId).toList();
    }

    /** 学科对本空间可见（平台公共或本空间私有），否则 403/404 */
    private Subject mustVisibleSubject(Long subjectId) {
        if (subjectId == null) {
            throw new BizException(ErrorCode.PARAM_ERROR, "学科不能为空");
        }
        Subject s = subjectMapper.selectById(subjectId);
        if (s == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "学科不存在");
        }
        Long teamId = SecurityUtils.getCurrentUser().getTeamId();
        if (s.getTeamId() != null && !s.getTeamId().equals(teamId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权访问其他空间的学科");
        }
        return s;
    }

    /** 必须是本空间私有的学科（用于写操作），平台公共的只读 */
    private Subject mustOwnSubject(Long subjectId) {
        Subject s = mustVisibleSubject(subjectId);
        if (s.getTeamId() == null) {
            throw new BizException(ErrorCode.FORBIDDEN, "平台公共学科为只读，仅可修改自己空间创建的学科");
        }
        return s;
    }
}
package com.aiqgen.stat.service;

import com.aiqgen.auth.entity.SysUser;
import com.aiqgen.auth.mapper.SysUserMapper;
import com.aiqgen.common.context.LoginUser;
import com.aiqgen.common.context.SecurityUtils;
import com.aiqgen.generate.entity.GenerateRecord;
import com.aiqgen.generate.mapper.GenerateRecordMapper;
import com.aiqgen.llm.entity.LlmCallLog;
import com.aiqgen.llm.mapper.LlmCallLogMapper;
import com.aiqgen.llm.service.LlmConfigService;
import com.aiqgen.llm.support.EffectiveLlmConfig;
import com.aiqgen.paper.entity.Paper;
import com.aiqgen.paper.mapper.PaperMapper;
import com.aiqgen.question.entity.Question;
import com.aiqgen.question.mapper.QuestionMapper;
import com.aiqgen.stat.dto.AdminStatsVO;
import com.aiqgen.stat.dto.DayCount;
import com.aiqgen.stat.dto.NameCount;
import com.aiqgen.stat.dto.StatsOverviewVO;
import com.aiqgen.subject.entity.Subject;
import com.aiqgen.subject.mapper.SubjectMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 统计服务：
 * - 教师（个人）统计：我的题目/试卷/生成记录 + 近 7 天趋势；
 * - 管理端（团队）统计：用户/题目/试卷/生成 + LLM 调用与配额 + 学科分布 + 调用趋势。
 * 团队维度数据依赖多租户插件自动追加 team_id。
 */
@Service
@RequiredArgsConstructor
public class StatsService {

    private final QuestionMapper questionMapper;
    private final PaperMapper paperMapper;
    private final GenerateRecordMapper recordMapper;
    private final LlmCallLogMapper callLogMapper;
    private final SysUserMapper userMapper;
    private final SubjectMapper subjectMapper;
    private final LlmConfigService llmConfigService;

    // ==================== 教师（个人）统计 ====================

    public StatsOverviewVO overview() {
        LoginUser me = SecurityUtils.getCurrentUser();
        StatsOverviewVO vo = new StatsOverviewVO();

        vo.setQuestionTotal(countQuestions(new LambdaQueryWrapper<Question>()
                .eq(Question::getCreatorId, me.getUserId())));
        vo.setQuestionApproved(countQuestions(new LambdaQueryWrapper<Question>()
                .eq(Question::getCreatorId, me.getUserId()).eq(Question::getStatus, "approved")));
        vo.setQuestionPending(countQuestions(new LambdaQueryWrapper<Question>()
                .eq(Question::getCreatorId, me.getUserId()).eq(Question::getStatus, "pending")));
        vo.setQuestionRejected(countQuestions(new LambdaQueryWrapper<Question>()
                .eq(Question::getCreatorId, me.getUserId()).eq(Question::getStatus, "rejected")));
        vo.setQuestionOnShelf(countQuestions(new LambdaQueryWrapper<Question>()
                .eq(Question::getCreatorId, me.getUserId()).eq(Question::getOnShelf, 1)));

        vo.setPaperTotal(countPapers(new LambdaQueryWrapper<Paper>()
                .eq(Paper::getCreatorId, me.getUserId())));
        vo.setPaperDraft(countPapers(new LambdaQueryWrapper<Paper>()
                .eq(Paper::getCreatorId, me.getUserId()).eq(Paper::getStatus, "draft")));
        vo.setPaperPublished(countPapers(new LambdaQueryWrapper<Paper>()
                .eq(Paper::getCreatorId, me.getUserId()).eq(Paper::getStatus, "published")));

        List<GenerateRecord> records = recordMapper.selectList(new LambdaQueryWrapper<GenerateRecord>()
                .eq(GenerateRecord::getUserId, me.getUserId())
                .select(GenerateRecord::getId, GenerateRecord::getStatus, GenerateRecord::getQuestionCount,
                        GenerateRecord::getDurationMs, GenerateRecord::getCreatedAt));
        fillGenerate(vo, records);
        vo.setRecentDays(dailyCount(records, GenerateRecord::getCreatedAt));
        return vo;
    }

    // ==================== 管理端（团队）统计 ====================

    public AdminStatsVO adminOverview() {
        LoginUser me = SecurityUtils.getCurrentUser();
        AdminStatsVO vo = new AdminStatsVO();

        vo.setUserTotal(countUsers(new LambdaQueryWrapper<>()));
        vo.setUserActive(countUsers(new LambdaQueryWrapper<SysUser>().eq(SysUser::getStatus, "active")));
        vo.setUserPending(countUsers(new LambdaQueryWrapper<SysUser>().eq(SysUser::getStatus, "pending")));
        vo.setUserDisabled(countUsers(new LambdaQueryWrapper<SysUser>().eq(SysUser::getStatus, "disabled")));

        vo.setQuestionTotal(countQuestions(new LambdaQueryWrapper<>()));
        vo.setQuestionApproved(countQuestions(new LambdaQueryWrapper<Question>().eq(Question::getStatus, "approved")));
        vo.setQuestionPending(countQuestions(new LambdaQueryWrapper<Question>().eq(Question::getStatus, "pending")));
        vo.setQuestionRejected(countQuestions(new LambdaQueryWrapper<Question>().eq(Question::getStatus, "rejected")));

        vo.setPaperTotal(countPapers(new LambdaQueryWrapper<>()));
        vo.setPaperDraft(countPapers(new LambdaQueryWrapper<Paper>().eq(Paper::getStatus, "draft")));
        vo.setPaperPublished(countPapers(new LambdaQueryWrapper<Paper>().eq(Paper::getStatus, "published")));

        List<GenerateRecord> records = recordMapper.selectList(new LambdaQueryWrapper<GenerateRecord>()
                .select(GenerateRecord::getId, GenerateRecord::getStatus, GenerateRecord::getQuestionCount,
                        GenerateRecord::getDurationMs, GenerateRecord::getCreatedAt));
        vo.setGenTotal(records.size());
        int success = (int) records.stream().filter(r -> "success".equals(r.getStatus())).count();
        vo.setGenSuccess(success);
        vo.setGenSuccessRate(records.isEmpty() ? 0 : round1(success * 100.0 / records.size()));
        long sumDur = records.stream().mapToLong(r -> r.getDurationMs() == null ? 0 : r.getDurationMs()).sum();
        vo.setGenAvgDurationMs(records.isEmpty() ? 0 : sumDur / records.size());

        List<LlmCallLog> calls = callLogMapper.selectList(new LambdaQueryWrapper<LlmCallLog>()
                .select(LlmCallLog::getId, LlmCallLog::getPromptTokens, LlmCallLog::getCompletionTokens,
                        LlmCallLog::getDurationMs, LlmCallLog::getCreatedAt));
        vo.setLlmTotalCalls(calls.size());
        LocalDate today = LocalDate.now();
        int todayCalls = (int) calls.stream()
                .filter(c -> c.getCreatedAt() != null && c.getCreatedAt().toLocalDate().equals(today)).count();
        vo.setLlmTodayCalls(todayCalls);
        long tokens = calls.stream().mapToLong(c -> (c.getPromptTokens() == null ? 0 : c.getPromptTokens())
                + (c.getCompletionTokens() == null ? 0 : c.getCompletionTokens())).sum();
        vo.setLlmTotalTokens(tokens);
        long sumCdur = calls.stream().mapToLong(c -> c.getDurationMs() == null ? 0 : c.getDurationMs()).sum();
        vo.setLlmAvgDurationMs(calls.isEmpty() ? 0 : sumCdur / calls.size());
        try {
            EffectiveLlmConfig cfg = llmConfigService.getEffective(me.getTeamId());
            vo.setLlmQuota(cfg.getDailyQuota() == null ? 0 : cfg.getDailyQuota());
        } catch (Exception e) {
            vo.setLlmQuota(0);
        }
        vo.setLlmQuotaUsed(todayCalls);

        List<Question> qs = questionMapper.selectList(new LambdaQueryWrapper<Question>()
                .select(Question::getSubjectId));
        Map<Long, Long> bySubject = qs.stream().filter(q -> q.getSubjectId() != null)
                .collect(Collectors.groupingBy(Question::getSubjectId, Collectors.counting()));
        List<NameCount> dist = new ArrayList<>();
        if (!bySubject.isEmpty()) {
            Map<Long, String> names = new HashMap<>();
            for (Subject s : subjectMapper.selectBatchIds(bySubject.keySet())) {
                names.put(s.getId(), s.getName());
            }
            bySubject.entrySet().stream()
                    .sorted(Map.Entry.<Long, Long>comparingByValue().reversed())
                    .forEach(e -> dist.add(new NameCount(names.getOrDefault(e.getKey(), "未知"),
                            Math.toIntExact(e.getValue()))));
        }
        vo.setSubjectDist(dist);
        vo.setCallTrend(dailyCount(calls, LlmCallLog::getCreatedAt));
        return vo;
    }

    // ---------------- helpers ----------------

    private void fillGenerate(StatsOverviewVO vo, List<GenerateRecord> records) {
        vo.setGenTotal(records.size());
        int success = 0, partial = 0, fail = 0, sumQ = 0, today = 0;
        long sumDur = 0;
        LocalDate now = LocalDate.now();
        for (GenerateRecord r : records) {
            String s = r.getStatus() == null ? "fail" : r.getStatus();
            if ("success".equals(s)) {
                success++;
            } else if ("partial".equals(s)) {
                partial++;
            } else {
                fail++;
            }
            if (r.getQuestionCount() != null) {
                sumQ += r.getQuestionCount();
            }
            if (r.getDurationMs() != null) {
                sumDur += r.getDurationMs();
            }
            if (r.getCreatedAt() != null && r.getCreatedAt().toLocalDate().equals(now)) {
                today++;
            }
        }
        vo.setGenSuccess(success);
        vo.setGenPartial(partial);
        vo.setGenFail(fail);
        vo.setGenTotalQuestions(sumQ);
        vo.setGenToday(today);
        vo.setGenSuccessRate(records.isEmpty() ? 0 : round1(success * 100.0 / records.size()));
        vo.setGenAvgDurationMs(records.isEmpty() ? 0 : sumDur / records.size());
    }

    private <T> List<DayCount> dailyCount(List<T> list, Function<T, LocalDateTime> timeFn) {
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(6);
        Map<LocalDate, Integer> byDay = new HashMap<>();
        for (T item : list) {
            LocalDateTime t = timeFn.apply(item);
            if (t == null) {
                continue;
            }
            LocalDate d = t.toLocalDate();
            if (!d.isBefore(start)) {
                byDay.merge(d, 1, Integer::sum);
            }
        }
        List<DayCount> result = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            result.add(new DayCount(d.toString().substring(5), byDay.getOrDefault(d, 0)));
        }
        return result;
    }

    private int countQuestions(LambdaQueryWrapper<Question> w) {
        return Math.toIntExact(questionMapper.selectCount(w));
    }

    private int countPapers(LambdaQueryWrapper<Paper> w) {
        return Math.toIntExact(paperMapper.selectCount(w));
    }

    private int countUsers(LambdaQueryWrapper<SysUser> w) {
        return Math.toIntExact(userMapper.selectCount(w));
    }

    private double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}

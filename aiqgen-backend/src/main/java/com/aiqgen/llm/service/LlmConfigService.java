package com.aiqgen.llm.service;

import com.aiqgen.common.context.LoginUser;
import com.aiqgen.common.context.SecurityUtils;
import com.aiqgen.common.enums.ErrorCode;
import com.aiqgen.common.exception.BizException;
import com.aiqgen.common.util.CryptoUtil;
import com.aiqgen.llm.dto.LlmConfigUpdateRequest;
import com.aiqgen.llm.dto.LlmConfigVO;
import com.aiqgen.llm.entity.LlmCallLog;
import com.aiqgen.llm.entity.LlmConfig;
import com.aiqgen.llm.mapper.LlmCallLogMapper;
import com.aiqgen.llm.mapper.LlmConfigMapper;
import com.aiqgen.llm.support.CallContext;
import com.aiqgen.llm.support.EffectiveLlmConfig;
import com.aiqgen.llm.support.LlmClient;
import com.aiqgen.llm.support.LlmResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;

/**
 * LLM 配置服务：
 * - 生效优先级：空间配置（存在且启用且有 key）> 平台默认；
 * - v1 简化：管理员保存的配置写入平台默认行（team_id NULL，全空间共享），
 *   后续 P6 开放空间级自配 Key 覆盖；
 * - apiKey AES-GCM 加密存储、接口只返回掩码。
 */
@Service
@RequiredArgsConstructor
public class LlmConfigService {

    private final LlmConfigMapper configMapper;
    private final LlmCallLogMapper callLogMapper;
    private final LlmClient llmClient;

    @Value("${aiqgen.crypto.secret}")
    private String cryptoSecret;

    /** 当前生效配置视图（含来源标识） */
    public LlmConfigVO getVo() {
        LoginUser me = SecurityUtils.getCurrentUser();
        LlmConfig space = findByTeam(me.getTeamId());
        LlmConfig platform = findByTeam(null);
        boolean fromSpace = space != null && space.getEnabled() == 1 && StringUtils.hasText(space.getApiKey());
        LlmConfig effective = fromSpace ? space : platform;
        if (effective == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "尚未配置大模型接口参数");
        }
        return toVo(effective, fromSpace ? "space" : "platform");
    }

    /** 保存配置（v1：写入平台默认行；apiKey 留空则沿用旧值） */
    public LlmConfigVO save(LlmConfigUpdateRequest req) {
        LlmConfig platform = findByTeam(null);
        boolean isNew = platform == null;
        if (isNew) {
            platform = new LlmConfig();
        }
        platform.setBaseUrl(req.getBaseUrl());
        if (StringUtils.hasText(req.getApiKey())) {
            platform.setApiKey(CryptoUtil.encrypt(req.getApiKey(), cryptoSecret));
        }
        platform.setModel(req.getModel());
        platform.setTemperature(req.getTemperature());
        platform.setMaxTokens(req.getMaxTokens());
        platform.setTimeoutMs(req.getTimeoutMs());
        platform.setDailyQuota(req.getDailyQuota());
        platform.setEnabled(Boolean.TRUE.equals(req.getEnabled()) ? 1 : 0);
        if (isNew) {
            configMapper.insert(platform);
        } else {
            configMapper.updateById(platform);
        }
        return toVo(platform, "platform");
    }

    /** 连通测试：真实最小请求 */
    public LlmConfigVO test() {
        LoginUser me = SecurityUtils.getCurrentUser();
        EffectiveLlmConfig effective = getEffective(me.getTeamId());
        LlmResult result = llmClient.chat(
                CallContext.builder()
                        .teamId(me.getTeamId())
                        .userId(me.getUserId())
                        .businessType("test")
                        .jsonMode(false)
                        .build(),
                "你是连通性测试助手。",
                "请只回复两个字：正常",
                effective);
        LlmConfigVO vo = new LlmConfigVO();
        vo.setModel(result.getModel());
        vo.setMessage("连通成功，耗时 " + result.getDurationMs() + "ms，回复：" + truncate(result.getContent(), 60));
        return vo;
    }

    /** 生效配置（内部使用，apiKey 已解密） */
    public EffectiveLlmConfig getEffective(Long teamId) {
        LlmConfig space = findByTeam(teamId);
        LlmConfig platform = findByTeam(null);
        boolean fromSpace = space != null && space.getEnabled() == 1 && StringUtils.hasText(space.getApiKey());
        LlmConfig effective = fromSpace ? space : platform;
        if (effective == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "尚未配置大模型接口参数，请管理员在「模型配置」中配置");
        }
        if (!StringUtils.hasText(effective.getApiKey())) {
            throw new BizException(ErrorCode.CONFLICT, "尚未配置大模型 apiKey，请管理员在「模型配置」中配置");
        }
        return new EffectiveLlmConfig(
                effective.getBaseUrl(),
                CryptoUtil.decrypt(effective.getApiKey(), cryptoSecret),
                effective.getModel(),
                effective.getTemperature(),
                effective.getMaxTokens(),
                effective.getTimeoutMs(),
                effective.getDailyQuota());
    }

    /** 当日配额检查（当日调用次数 ≥ 配额 → 42900） */
    public void checkQuota(Long teamId) {
        EffectiveLlmConfig effective = getEffective(teamId);
        if (effective.getDailyQuota() == null || effective.getDailyQuota() <= 0) {
            return;
        }
        Long count = callLogMapper.selectCount(new LambdaQueryWrapper<LlmCallLog>()
                .eq(LlmCallLog::getTeamId, teamId)
                .ge(LlmCallLog::getCreatedAt, LocalDate.now().atStartOfDay()));
        if (count >= effective.getDailyQuota()) {
            throw new BizException(ErrorCode.QUOTA_EXCEEDED,
                    "今日大模型调用配额（" + effective.getDailyQuota() + " 次）已用尽，请明日再试或联系管理员调整");
        }
    }

    // ---------------- 私有 ----------------

    private LlmConfig findByTeam(Long teamId) {
        return configMapper.selectOne(new LambdaQueryWrapper<LlmConfig>()
                .eq(teamId != null, LlmConfig::getTeamId, teamId)
                .isNull(teamId == null, LlmConfig::getTeamId)
                .orderByAsc(LlmConfig::getId)
                .last("LIMIT 1"));
    }

    private LlmConfigVO toVo(LlmConfig c, String scope) {
        LlmConfigVO vo = new LlmConfigVO();
        vo.setBaseUrl(c.getBaseUrl());
        vo.setApiKeyMasked(StringUtils.hasText(c.getApiKey()) ? "****" : null);
        vo.setModel(c.getModel());
        vo.setTemperature(c.getTemperature());
        vo.setMaxTokens(c.getMaxTokens());
        vo.setTimeoutMs(c.getTimeoutMs());
        vo.setDailyQuota(c.getDailyQuota());
        vo.setEnabled(c.getEnabled() != null && c.getEnabled() == 1);
        vo.setScope(scope);
        return vo;
    }

    private String truncate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() > max ? s.substring(0, max) + "…" : s;
    }
}

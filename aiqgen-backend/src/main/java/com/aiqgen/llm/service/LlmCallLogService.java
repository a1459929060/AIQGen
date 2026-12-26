package com.aiqgen.llm.service;

import com.aiqgen.auth.entity.SysUser;
import com.aiqgen.auth.mapper.SysUserMapper;
import com.aiqgen.common.enums.ErrorCode;
import com.aiqgen.common.exception.BizException;
import com.aiqgen.common.result.PageResult;
import com.aiqgen.llm.dto.LlmCallLogDetailVO;
import com.aiqgen.llm.dto.LlmCallLogVO;
import com.aiqgen.llm.entity.LlmCallLog;
import com.aiqgen.llm.mapper.LlmCallLogMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 大模型调用日志（管理端）：
 * 列表分页（按业务类型/状态/关键词筛选，关键词匹配请求内容）+ 详情（含请求/响应原文）。
 * 日志不落 apiKey（调用时 apiKey 走请求头），故无需脱敏，前端展示请求/响应原文即可。
 */
@Service
@RequiredArgsConstructor
public class LlmCallLogService {

    private final LlmCallLogMapper callLogMapper;
    private final SysUserMapper userMapper;

    public PageResult<LlmCallLogVO> page(String businessType, String status, String keyword, int page, int size) {
        LambdaQueryWrapper<LlmCallLog> wrapper = new LambdaQueryWrapper<LlmCallLog>()
                .eq(StringUtils.hasText(businessType), LlmCallLog::getBusinessType, businessType)
                .eq(StringUtils.hasText(status), LlmCallLog::getStatus, status)
                .like(StringUtils.hasText(keyword), LlmCallLog::getRequestContent, keyword)
                .orderByDesc(LlmCallLog::getCreatedAt)
                .orderByDesc(LlmCallLog::getId);
        Page<LlmCallLog> p = callLogMapper.selectPage(new Page<>(page, size), wrapper);

        Set<Long> userIds = p.getRecords().stream().map(LlmCallLog::getUserId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> names = new java.util.HashMap<>();
        if (!userIds.isEmpty()) {
            for (SysUser u : userMapper.selectBatchIds(userIds)) {
                names.put(u.getId(), StringUtils.hasText(u.getRealName()) ? u.getRealName() : u.getUsername());
            }
        }

        List<LlmCallLogVO> list = new ArrayList<>();
        for (LlmCallLog log : p.getRecords()) {
            LlmCallLogVO vo = new LlmCallLogVO();
            vo.setId(log.getId());
            vo.setBusinessType(log.getBusinessType());
            vo.setModel(log.getModel());
            vo.setPromptTokens(log.getPromptTokens());
            vo.setCompletionTokens(log.getCompletionTokens());
            vo.setDurationMs(log.getDurationMs());
            vo.setStatus(log.getStatus());
            vo.setErrorMsg(log.getErrorMsg());
            vo.setUserId(log.getUserId());
            vo.setCreatorName(names.get(log.getUserId()));
            vo.setCreatedAt(log.getCreatedAt());
            list.add(vo);
        }

        PageResult<LlmCallLogVO> result = new PageResult<>();
        result.setList(list);
        result.setTotal(p.getTotal());
        result.setPage((int) p.getCurrent());
        result.setSize((int) p.getSize());
        return result;
    }

    public LlmCallLogDetailVO detail(Long id) {
        LlmCallLog log = callLogMapper.selectById(id);
        if (log == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "调用日志不存在");
        }
        LlmCallLogDetailVO vo = new LlmCallLogDetailVO();
        vo.setId(log.getId());
        vo.setBusinessType(log.getBusinessType());
        vo.setModel(log.getModel());
        vo.setPromptTokens(log.getPromptTokens());
        vo.setCompletionTokens(log.getCompletionTokens());
        vo.setDurationMs(log.getDurationMs());
        vo.setStatus(log.getStatus());
        vo.setErrorMsg(log.getErrorMsg());
        vo.setUserId(log.getUserId());
        vo.setCreatedAt(log.getCreatedAt());
        vo.setRequestContent(log.getRequestContent());
        vo.setResponseContent(log.getResponseContent());
        return vo;
    }
}

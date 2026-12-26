package com.aiqgen.common.context;

/**
 * 当前请求所属空间（team_id）上下文。
 * 由 JWT 解析后写入（P1 实装），MyBatis-Plus 租户插件统一注入查询条件；
 * 前端永不传 team_id，一律以后端 JWT 为准（《05-前后端开发约束规范》§4/§7）。
 */
public final class TenantContext {

    private static final ThreadLocal<Long> TEAM_ID = new ThreadLocal<>();

    private TenantContext() {
    }

    public static Long getTeamId() {
        return TEAM_ID.get();
    }

    public static void setTeamId(Long teamId) {
        TEAM_ID.set(teamId);
    }

    public static void clear() {
        TEAM_ID.remove();
    }
}

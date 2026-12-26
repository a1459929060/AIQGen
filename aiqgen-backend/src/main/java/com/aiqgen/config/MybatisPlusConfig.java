package com.aiqgen.config;

import com.aiqgen.common.context.TenantContext;
import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Set;

/**
 * MyBatis-Plus 配置（多租户地基，约束规范 §4）：
 * - 分页插件；
 * - 租户插件：业务表自动追加 team_id 条件（来自 TenantContext，由 JWT 填充，前端不传）；
 *   team_id 为 NULL 的平台公共表（subject/prompt_template/llm_config）不追加；
 *   未登录（TenantContext 为空）时不做任何过滤。
 */
@Configuration
@MapperScan("com.aiqgen.**.mapper")
public class MybatisPlusConfig {

    /**
     * 租户豁免表（不追加 team_id 条件）：
     * - team：无 team_id 列（多租户根，按登录用户定位）
     * - subject/prompt_template/llm_config：team_id 可空，NULL=平台公共（"平台公共+空间私有合并"在 Service 层处理）
     * - chapter/knowledge_point/question_knowledge/paper_question：无 team_id 列，经父表过滤
     */
    private static final Set<String> TENANT_EXEMPT_TABLES = Set.of(
            "team", "subject", "chapter", "knowledge_point",
            "prompt_template", "llm_config",
            "question_knowledge", "paper_question");

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        // 顺序很重要：租户插件必须在分页插件之前，否则分页 COUNT 查询不会追加 team_id 条件
        interceptor.addInnerInterceptor(new TenantLineInnerInterceptor(new TenantLineHandler() {
            @Override
            public Expression getTenantId() {
                return new LongValue(TenantContext.getTeamId());
            }

            /** 租户列名：本系统使用 team_id（MP 默认 tenant_id，必须覆写） */
            @Override
            public String getTenantIdColumn() {
                return "team_id";
            }

            @Override
            public boolean ignoreTable(String tableName) {
                Long teamId = TenantContext.getTeamId();
                return teamId == null || TENANT_EXEMPT_TABLES.contains(tableName.toLowerCase());
            }
        }));
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return interceptor;
    }
}

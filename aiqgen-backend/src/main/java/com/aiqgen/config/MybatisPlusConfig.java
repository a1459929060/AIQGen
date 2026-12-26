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

    /** 平台级公共表：team_id 可空（NULL=对所有空间可见），不参与租户过滤 */
    private static final Set<String> PLATFORM_TABLES = Set.of("subject", "prompt_template", "llm_config");

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        interceptor.addInnerInterceptor(new TenantLineInnerInterceptor(new TenantLineHandler() {
            @Override
            public Expression getTenantId() {
                return new LongValue(TenantContext.getTeamId());
            }

            @Override
            public boolean ignoreTable(String tableName) {
                Long teamId = TenantContext.getTeamId();
                return teamId == null || PLATFORM_TABLES.contains(tableName.toLowerCase());
            }
        }));
        return interceptor;
    }
}

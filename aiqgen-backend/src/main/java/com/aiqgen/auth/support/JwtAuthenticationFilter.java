package com.aiqgen.auth.support;

import com.aiqgen.common.context.LoginUser;
import com.aiqgen.common.context.TenantContext;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * JWT 认证过滤器：
 * 1) 解析 Authorization: Bearer <token>；
 * 2) 成功后写入 SecurityContext（principal=LoginUser，权限 ROLE_{role}）；
 * 3) 同步写入 TenantContext（多租户过滤地基），请求结束清理；
 * 4) token 无效时标记属性，由 AuthenticationEntryPoint 返回 40101。
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String TOKEN_INVALID_ATTR = "aiqgen.tokenInvalid";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtUtil jwtUtil;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        try {
            if (header != null && header.startsWith(BEARER_PREFIX)) {
                LoginUser user = jwtUtil.parse(header.substring(BEARER_PREFIX.length()));
                TenantContext.setTeamId(user.getTeamId());
                UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                        user, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole())));
                SecurityContextHolder.getContext().setAuthentication(auth);
            } else if (header != null) {
                request.setAttribute(TOKEN_INVALID_ATTR, true);
            }
        } catch (JwtException | IllegalArgumentException e) {
            request.setAttribute(TOKEN_INVALID_ATTR, true);
            SecurityContextHolder.clearContext();
        }
        try {
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }
}

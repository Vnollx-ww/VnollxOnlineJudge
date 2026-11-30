package com.example.vnollxonlinejudge.filter;

import com.example.vnollxonlinejudge.model.base.RedisKeyType;
import com.example.vnollxonlinejudge.service.RedisService;
import com.example.vnollxonlinejudge.utils.JwtToken;
import com.example.vnollxonlinejudge.utils.UserContextHolder;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Objects;

@Component
@Order(1)
public class TokenFilter implements Filter {
    private static final Logger logger = LoggerFactory.getLogger(TokenFilter.class);
    private static final String AUTH_HEADER = "Authorization";
    private static final String TOKEN_PREFIX = "Bearer ";

    /** 完全公开、不需要解析登录态的路径。 */
    private static final String[] PUBLIC_PATHS = {
            "/api/v1/user/login",
            "/api/v1/user/register",
            "/api/v1/user/forget",
            "/api/v1/problem/\\d+",
            "/api/v1/problem/count",
            "/api/v1/user/count",
            "/api/v1/competition/count",
            "/api/v1/competition/\\d+"
    };

    /** 允许匿名访问；若携带有效 token，则解析并设置当前用户。 */
    private static final String[] OPTIONAL_AUTH_PATHS = {
            "/api/v1/user/\\d+",
            "/api/v1/competition/ranklist-detail",
            "/api/v1/competition/ranklist-submissions",
            "/api/v1/submission/list",
            "/api/v1/submission/count"
    };

    private final RedisService redisService;

    @Autowired
    public TokenFilter(RedisService redisService) {
        this.redisService = redisService;
    }

    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain filterChain) {
        HttpServletRequest request = (HttpServletRequest) servletRequest;
        HttpServletResponse response = (HttpServletResponse) servletResponse;
        String requestURI = request.getRequestURI();
        try {
            if (matchesAny(requestURI, PUBLIC_PATHS)) {
                filterChain.doFilter(request, response);
                return;
            }

            boolean optionalAuth = matchesAny(requestURI, OPTIONAL_AUTH_PATHS);
            String token = extractToken(request);
            if (token == null || token.isBlank()) {
                if (optionalAuth) {
                    filterChain.doFilter(request, response);
                    return;
                }
                unauthorized(response, "不是哥们，token呢？");
                return;
            }

            if (!JwtToken.validateToken(token)) {
                if (optionalAuth) {
                    // 公开页面不应被本地过期 token 卡死，按匿名访问处理
                    filterChain.doFilter(request, response);
                    return;
                }
                unauthorized(response, "无效的Token");
                return;
            }

            String userIdValue = JwtToken.getUserIdFromToken(token);
            String identity = JwtToken.getUserIdentityFromToken(token);
            if (userIdValue == null) {
                if (optionalAuth) {
                    filterChain.doFilter(request, response);
                    return;
                }
                unauthorized(response, "无效的Token");
                return;
            }

            Long userId = Long.parseLong(userIdValue);
            String loginTokenKey = RedisKeyType.LOGIN_TOKEN.generateKey(userId);
            String latestToken = redisService.getValueByKey(loginTokenKey);
            if (latestToken == null) {
                redisService.setKey(loginTokenKey, token, 86400L);
            } else if (!Objects.equals(latestToken, token)) {
                unauthorized(response, "账号已在其他设备登录");
                return;
            }

            String logoutKey = RedisKeyType.LOGOUT.generateKey(userId);
            if (redisService.IsExists(logoutKey)) {
                redisService.deleteKey(logoutKey);
                redisService.setKey(token, "", 86400L);
                unauthorized(response, "无效的Token");
                return;
            }

            request.setAttribute("userId", userId);
            request.setAttribute("identity", identity);
            UserContextHolder.setCurrentUserId(userId);
            if (identity != null) {
                UserContextHolder.setCurrentUserIdentity(identity);
            }

            filterChain.doFilter(request, response);
        } catch (Exception e) {
            logger.error("TokenFilter处理请求时发生异常: {}", requestURI, e);
            if (!response.isCommitted()) {
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                try {
                    response.getWriter().println("服务器内部错误");
                } catch (Exception ignored) {
                }
            }
        } finally {
            try {
                UserContextHolder.clear();
            } catch (Exception e) {
                logger.error("清理UserContextHolder时发生异常", e);
            }
        }
    }

    private String extractToken(HttpServletRequest request) {
        String authHeader = request.getHeader(AUTH_HEADER);
        if (authHeader != null && authHeader.startsWith(TOKEN_PREFIX)) {
            return authHeader.substring(TOKEN_PREFIX.length());
        }
        return null;
    }

    private boolean matchesAny(String uri, String[] patterns) {
        for (String pattern : patterns) {
            if (pattern.contains("\\d+")) {
                if (uri.matches("^" + pattern + "$")) {
                    return true;
                }
            } else if (uri.equals(pattern)) {
                return true;
            }
        }
        return false;
    }

    private void unauthorized(HttpServletResponse response, String message) {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        try {
            response.getWriter().println(message);
        } catch (Exception ignored) {
        }
    }
}

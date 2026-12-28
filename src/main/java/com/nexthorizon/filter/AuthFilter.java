package com.nexthorizon.filter;

import com.nexthorizon.util.JsonUtil;
import com.nexthorizon.util.TokenUtil;

import javax.servlet.*;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Set;

/**
 * Authenticates all protected /api/* routes via server-side HttpSession
 * and validates X-CSRF-Token on state-changing HTTP methods.
 */
public class AuthFilter implements Filter {
    public static final String SESSION_USER_ID = "NH_USER_ID";
    public static final String SESSION_USER_EMAIL = "NH_USER_EMAIL";
    public static final String SESSION_USER_ROLE = "NH_USER_ROLE";
    public static final String SESSION_CSRF_TOKEN = "NH_CSRF_TOKEN";

    private static final Set<String> MUTATING_METHODS = Set.of("POST", "PUT", "PATCH", "DELETE");

    @Override
    public void init(FilterConfig filterConfig) {
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        String contextPath = req.getContextPath();
        String uri = req.getRequestURI();
        String path = (!contextPath.isEmpty() && uri.startsWith(contextPath))
            ? uri.substring(contextPath.length())
            : uri;

        if ((!path.equals("/api") && !path.startsWith("/api/")) || isPublicEndpoint(req.getMethod(), path)) {
            chain.doFilter(request, response);
            return;
        }

        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute(SESSION_USER_ID) == null) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_UNAUTHORIZED,
                "Authentication required. Please sign in to continue.", null);
            return;
        }

        if (MUTATING_METHODS.contains(req.getMethod().toUpperCase())) {
            String expected = (String) session.getAttribute(SESSION_CSRF_TOKEN);
            String provided = req.getHeader("X-CSRF-Token");
            if (expected == null || !TokenUtil.constantTimeEquals(expected, provided)) {
                JsonUtil.writeError(resp, HttpServletResponse.SC_FORBIDDEN,
                    "Invalid or missing CSRF token. Refresh the page and try again.", null);
                return;
            }
        }

        chain.doFilter(request, response);
    }

    private boolean isPublicEndpoint(String method, String path) {
        if (path.equals("/api/auth/status")
            || path.equals("/api/auth/csrf")
            || path.equals("/api/auth/login")
            || path.equals("/api/auth/register")
            || path.equals("/api/auth/logout")
            || path.equals("/api/auth/forgot-password")
            || path.equals("/api/auth/reset-password")
            || path.equals("/api/auth/bootstrap-admin")) {
            return true;
        }
        // Public read-only catalog endpoints for explorer preview on landing page
        if ("GET".equalsIgnoreCase(method)) {
            return path.equals("/api/roles")
                || path.startsWith("/api/roles/")
                || path.equals("/api/skills/categories")
                || path.equals("/api/resources")
                || path.equals("/api/health");
        }
        return false;
    }

    @Override
    public void destroy() {
    }
}

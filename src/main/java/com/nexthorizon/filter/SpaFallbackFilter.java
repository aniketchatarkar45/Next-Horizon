package com.nexthorizon.filter;

import javax.servlet.*;
import javax.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.Set;

/**
 * Ensures React Router client-side routes work smoothly after browser refresh
 * when the React production build is bundled inside Apache Tomcat 9 WAR.
 * Passes through /api/* requests and real static asset files untouched.
 */
public class SpaFallbackFilter implements Filter {
    private static final Set<String> STATIC_EXTENSIONS = Set.of(
        ".js", ".mjs", ".css", ".map", ".svg", ".png", ".jpg", ".jpeg", ".webp",
        ".gif", ".ico", ".woff", ".woff2", ".ttf", ".json", ".txt", ".xml"
    );

    @Override
    public void init(FilterConfig filterConfig) {
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        String contextPath = req.getContextPath();
        String uri = req.getRequestURI();
        String path = (!contextPath.isEmpty() && uri.startsWith(contextPath))
            ? uri.substring(contextPath.length())
            : uri;

        if (path.isEmpty() || path.equals("/") || path.equals("/api") || path.startsWith("/api/") || path.startsWith("/WEB-INF/") || isStaticAsset(path)) {
            chain.doFilter(request, response);
            return;
        }

        req.getRequestDispatcher("/index.html").forward(request, response);
    }

    private boolean isStaticAsset(String path) {
        if (path.startsWith("/assets/") || path.startsWith("/src/assets/")) {
            return true;
        }
        int lastDot = path.lastIndexOf('.');
        if (lastDot < 0) return false;
        String ext = path.substring(lastDot).toLowerCase();
        return STATIC_EXTENSIONS.contains(ext);
    }

    @Override
    public void destroy() {
    }
}

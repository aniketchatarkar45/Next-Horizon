package com.nexthorizon.filter;

import com.nexthorizon.util.JsonUtil;

import javax.servlet.*;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;

public class AdminFilter implements Filter {
    @Override
    public void init(FilterConfig filterConfig) {
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;
        HttpSession session = req.getSession(false);

        if (session == null || session.getAttribute(AuthFilter.SESSION_USER_ID) == null) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_UNAUTHORIZED,
                "Authentication required.", null);
            return;
        }
        String role = (String) session.getAttribute(AuthFilter.SESSION_USER_ROLE);
        if (!"ADMIN".equals(role)) {
            JsonUtil.writeError(resp, HttpServletResponse.SC_FORBIDDEN,
                "Administrator access required for this action.", null);
            return;
        }
        chain.doFilter(request, response);
    }

    @Override
    public void destroy() {
    }
}

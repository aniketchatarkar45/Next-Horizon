package com.nexthorizon.servlet;

import com.nexthorizon.exception.AppException;
import com.nexthorizon.filter.AuthFilter;
import com.nexthorizon.util.JsonUtil;

import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;

public abstract class BaseServlet extends HttpServlet {
    protected long requireUserId(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute(AuthFilter.SESSION_USER_ID) == null) {
            throw AppException.unauthorized("Authentication required.");
        }
        return (Long) session.getAttribute(AuthFilter.SESSION_USER_ID);
    }

    protected Long optionalUserId(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null || session.getAttribute(AuthFilter.SESSION_USER_ID) == null) {
            return null;
        }
        return (Long) session.getAttribute(AuthFilter.SESSION_USER_ID);
    }

    protected void handleError(HttpServletResponse resp, Throwable ex) throws IOException {
        if (ex instanceof AppException ae) {
            JsonUtil.writeError(resp, ae.getStatusCode(), ae.getMessage(),
                ae.getFieldErrors().isEmpty() ? null : ae.getFieldErrors());
            return;
        }
        if (ex instanceof SQLException sqlEx) {
            int code = sqlEx.getErrorCode();
            if (code == 1) { // Oracle ORA-00001 unique constraint violated
                JsonUtil.writeError(resp, HttpServletResponse.SC_CONFLICT,
                    "A record with the same unique value already exists.", null);
                return;
            }
            if (code == 2291 || code == 2292) { // ORA-02291 / ORA-02292 FK integrity
                JsonUtil.writeError(resp, HttpServletResponse.SC_CONFLICT,
                    "Operation conflicts with related records in the database.", null);
                return;
            }
            System.err.println("[NextHorizon] SQL error (" + code + "): " + sqlEx.getMessage());
            JsonUtil.writeError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                "A database error occurred while processing your request.", null);
            return;
        }
        System.err.println("[NextHorizon] Unexpected error: " + ex.getClass().getSimpleName() + " - " + ex.getMessage());
        JsonUtil.writeError(resp, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
            "An unexpected server error occurred. Please try again later.", null);
    }
}

package com.nexthorizon.servlet;

import com.nexthorizon.config.AppConfig;
import com.nexthorizon.dao.UserDao;
import com.nexthorizon.exception.AppException;
import com.nexthorizon.filter.AuthFilter;
import com.nexthorizon.service.AuthService;
import com.nexthorizon.util.JsonUtil;
import com.nexthorizon.util.TokenUtil;

import javax.servlet.annotation.WebServlet;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Map;

@WebServlet(urlPatterns = {"/api/auth/*"})
public class AuthServlet extends BaseServlet {
    private final AuthService authService = new AuthService();
    private final UserDao userDao = new UserDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            switch (path) {
                case "/status" -> JsonUtil.writeSuccess(resp, 200, "Auth status retrieved.",
                    Map.of("adminBootstrapAvailable", authService.isAdminBootstrapAvailable()));
                case "/csrf" -> {
                    HttpSession session = req.getSession(true);
                    String token = ensureCsrf(session);
                    JsonUtil.writeSuccess(resp, 200, "CSRF token ready.", Map.of("csrfToken", token));
                }
                case "/me" -> {
                    long userId = requireUserId(req);
                    Map<String, Object> profile = userDao.getProfileByUserId(userId)
                        .orElseThrow(() -> AppException.notFound("Account not found."));
                    HttpSession session = req.getSession(false);
                    String csrf = ensureCsrf(session);
                    JsonUtil.writeSuccess(resp, 200, "Session active.",
                        Map.of("user", profile, "csrfToken", csrf));
                }
                default -> throw AppException.notFound("Unknown authentication endpoint.");
            }
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getPathInfo() == null ? "" : req.getPathInfo();
        try {
            switch (path) {
                case "/register" -> {
                    RegisterReq body = JsonUtil.readBody(req, RegisterReq.class);
                    // ROLE is strictly hardcoded to USER inside AuthService.registerUser()
                    long userId = authService.registerUser(body.fullName(), body.email(), body.password(), body.confirmPassword());
                    Map<String, Object> profile = userDao.getProfileByUserId(userId).orElseThrow();
                    String csrf = establishSession(req, resp, userId, body.email().trim(), "USER");
                    JsonUtil.writeSuccess(resp, 201, "Account created successfully.",
                        Map.of("user", profile, "csrfToken", csrf));
                }
                case "/bootstrap-admin" -> {
                    BootstrapReq body = JsonUtil.readBody(req, BootstrapReq.class);
                    long adminId = authService.bootstrapFirstAdmin(
                        body.fullName(), body.email(), body.password(), body.confirmPassword(), body.setupToken());
                    Map<String, Object> profile = userDao.getProfileByUserId(adminId).orElseThrow();
                    String csrf = establishSession(req, resp, adminId, body.email().trim(), "ADMIN");
                    JsonUtil.writeSuccess(resp, 201, "First administrator account initialized and bootstrap locked.",
                        Map.of("user", profile, "csrfToken", csrf));
                }
                case "/login" -> {
                    LoginReq body = JsonUtil.readBody(req, LoginReq.class);
                    UserDao.UserRow user = authService.authenticate(body.email(), body.password());
                    String csrf = establishSession(req, resp, user.userId(), user.email(), user.role());
                    Map<String, Object> profile = userDao.getProfileByUserId(user.userId()).orElseThrow();
                    JsonUtil.writeSuccess(resp, 200, "Signed in successfully.",
                        Map.of("user", profile, "csrfToken", csrf));
                }
                case "/logout" -> {
                    HttpSession session = req.getSession(false);
                    if (session != null) session.invalidate();
                    Cookie clear = new Cookie("NH_SESSIONID", "");
                    clear.setMaxAge(0);
                    clear.setPath(req.getContextPath().isEmpty() ? "/" : req.getContextPath());
                    clear.setHttpOnly(true);
                    resp.addCookie(clear);
                    JsonUtil.writeSuccess(resp, 200, "Signed out successfully.", null);
                }
                case "/forgot-password" -> {
                    ForgotReq body = JsonUtil.readBody(req, ForgotReq.class);
                    JsonUtil.writeSuccess(resp, 200, "Password reset request processed.",
                        authService.createPasswordReset(body.email()));
                }
                case "/reset-password" -> {
                    ResetReq body = JsonUtil.readBody(req, ResetReq.class);
                    authService.resetPassword(body.token(), body.newPassword(), body.confirmPassword());
                    JsonUtil.writeSuccess(resp, 200, "Password updated successfully. You may now sign in.", null);
                }
                default -> throw AppException.notFound("Unknown authentication endpoint.");
            }
        } catch (Exception ex) {
            handleError(resp, ex);
        }
    }

    private String establishSession(HttpServletRequest req, HttpServletResponse resp, long userId, String email, String role) {
        HttpSession old = req.getSession(false);
        if (old != null) old.invalidate();
        HttpSession session = req.getSession(true);
        session.setMaxInactiveInterval(30 * 60);
        session.setAttribute(AuthFilter.SESSION_USER_ID, userId);
        session.setAttribute(AuthFilter.SESSION_USER_EMAIL, email);
        session.setAttribute(AuthFilter.SESSION_USER_ROLE, role);
        String csrf = TokenUtil.generateToken(24);
        session.setAttribute(AuthFilter.SESSION_CSRF_TOKEN, csrf);
        // Set hardened SameSite=Lax cookie header (Tomcat 9)
        String cookiePath = req.getContextPath().isEmpty() ? "/" : req.getContextPath();
        String secureFlag = AppConfig.isCookieSecure() ? "; Secure" : "";
        resp.addHeader("Set-Cookie", "NH_SESSIONID=" + session.getId()
            + "; Path=" + cookiePath + "; HttpOnly; SameSite=Lax" + secureFlag);
        return csrf;
    }

    private String ensureCsrf(HttpSession session) {
        String existing = (String) session.getAttribute(AuthFilter.SESSION_CSRF_TOKEN);
        if (existing == null || existing.isBlank()) {
            existing = TokenUtil.generateToken(24);
            session.setAttribute(AuthFilter.SESSION_CSRF_TOKEN, existing);
        }
        return existing;
    }

    private record RegisterReq(String fullName, String email, String password, String confirmPassword) {}
    private record BootstrapReq(String fullName, String email, String password, String confirmPassword, String setupToken) {}
    private record LoginReq(String email, String password) {}
    private record ForgotReq(String email) {}
    private record ResetReq(String token, String newPassword, String confirmPassword) {}
}

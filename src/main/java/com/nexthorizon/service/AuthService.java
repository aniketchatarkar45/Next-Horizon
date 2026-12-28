package com.nexthorizon.service;

import com.nexthorizon.config.AppConfig;
import com.nexthorizon.dao.AnalyticsDao;
import com.nexthorizon.dao.UserDao;
import com.nexthorizon.exception.AppException;
import com.nexthorizon.util.PasswordUtil;
import com.nexthorizon.util.TokenUtil;
import com.nexthorizon.util.ValidationUtil;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class AuthService {
    private static final int RESET_TOKEN_EXPIRY_MINUTES = 30;
    private static final String GENERIC_RESET_MESSAGE =
        "If an active account exists for that email address, a password reset link has been sent.";

    private final UserDao userDao;
    private final AnalyticsDao analyticsDao;
    private final PasswordResetMailer mailer;

    public AuthService() {
        this(new UserDao(), new AnalyticsDao(), new SmtpPasswordResetMailer());
    }

    public AuthService(UserDao userDao, AnalyticsDao analyticsDao, PasswordResetMailer mailer) {
        this.userDao = userDao;
        this.analyticsDao = analyticsDao;
        this.mailer = mailer;
    }

    public boolean isAdminBootstrapAvailable() throws SQLException {
        return userDao.isAdminBootstrapAvailable();
    }

    /**
     * Secure one-time first-admin bootstrap.
     * Requires admin.bootstrap.token in external db.properties (min 16 chars)
     * and atomically locks NH_SYSTEM_BOOTSTRAP (BOOTSTRAP_ID = 1) inside Oracle.
     */
    public long bootstrapFirstAdmin(String fullName, String email, String password, String confirmPassword, String setupToken) throws SQLException {
        String configuredToken = AppConfig.getAdminBootstrapToken();
        if (configuredToken.length() < 16 || "CHANGE_ME_BEFORE_FIRST_RUN".equals(configuredToken)) {
            throw AppException.forbidden(
                "First-admin setup is locked until admin.bootstrap.token (16+ characters) is configured in external db.properties."
            );
        }
        if (!TokenUtil.constantTimeEquals(configuredToken, setupToken)) {
            throw AppException.forbidden("Invalid admin bootstrap setup token.");
        }
        Map<String, String> errors = validateRegistration(fullName, email, password, confirmPassword);
        if (!errors.isEmpty()) {
            throw AppException.validation("Please fix the highlighted fields.", errors);
        }
        if (userDao.emailExists(email.trim())) {
            throw AppException.conflict("An account with this email already exists.");
        }
        try {
            long adminId = userDao.createUser(email.trim(), PasswordUtil.hash(password), fullName.trim(), "ADMIN");
            analyticsDao.writeAuditLog(adminId, "BOOTSTRAP_ADMIN", "NH_USERS", adminId, "Initialized first ADMIN account.");
            return adminId;
        } catch (IllegalStateException ex) {
            if ("ADMIN_ALREADY_EXISTS".equals(ex.getMessage())) {
                throw AppException.conflict("First-admin setup is already completed and permanently locked.");
            }
            throw ex;
        }
    }

    /**
     * Public registration ALWAYS assigns ROLE = 'USER' regardless of client payload.
     */
    public long registerUser(String fullName, String email, String password, String confirmPassword) throws SQLException {
        Map<String, String> errors = validateRegistration(fullName, email, password, confirmPassword);
        if (!errors.isEmpty()) {
            throw AppException.validation("Please correct the registration details.", errors);
        }
        if (userDao.emailExists(email.trim())) {
            throw AppException.conflict("An account with that email address already exists.");
        }
        return userDao.createUser(email.trim(), PasswordUtil.hash(password), fullName.trim(), "USER");
    }

    public UserDao.UserRow authenticate(String email, String password) throws SQLException {
        if (ValidationUtil.isBlank(email) || ValidationUtil.isBlank(password)) {
            throw AppException.validation("Email and password are required.",
                Map.of("email", "Enter your email address.", "password", "Enter your password."));
        }
        Optional<UserDao.UserRow> found = userDao.findByEmail(email.trim());
        if (found.isEmpty() || !PasswordUtil.verify(password, found.get().passwordHash())) {
            throw AppException.unauthorized("Invalid email or password.");
        }
        if (!found.get().active()) {
            throw AppException.forbidden("Your account is currently deactivated. Contact an administrator.");
        }
        userDao.updateLastLogin(found.get().userId());
        return found.get();
    }

    /**
     * Initiates password recovery using configured SMTP delivery.
     * Raw reset tokens are NEVER logged and NEVER returned in API responses.
     */
    public Map<String, Object> createPasswordReset(String email) throws SQLException {
        if (!mailer.isConfigured()) {
            throw AppException.serviceUnavailable(
                "Password recovery email delivery is not configured on this server. Contact the system administrator to configure SMTP settings."
            );
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("message", GENERIC_RESET_MESSAGE);
        if (!ValidationUtil.isValidEmail(email)) {
            return out;
        }

        Optional<UserDao.UserRow> found = userDao.findByEmail(email.trim());
        if (found.isPresent() && found.get().active()) {
            String rawToken = TokenUtil.generateToken(24);
            String tokenHash = TokenUtil.sha256Hex(rawToken);
            userDao.storePasswordResetToken(
                found.get().userId(),
                tokenHash,
                Instant.now().plus(RESET_TOKEN_EXPIRY_MINUTES, ChronoUnit.MINUTES)
            );
            String encodedToken = URLEncoder.encode(rawToken, StandardCharsets.UTF_8);
            String resetLink = AppConfig.getAppBaseUrl() + "/forgot-password?token=" + encodedToken;
            try {
                mailer.sendPasswordResetEmail(
                    found.get().email(),
                    found.get().fullName(),
                    resetLink,
                    RESET_TOKEN_EXPIRY_MINUTES
                );
            } catch (RuntimeException ex) {
                try {
                    userDao.deletePasswordResetByTokenHash(tokenHash);
                } catch (SQLException cleanupEx) {
                    System.err.println("[NextHorizon][PasswordReset] Failed to clean up undelivered reset token: "
                        + cleanupEx.getClass().getSimpleName());
                }
                throw ex;
            }
        }
        return out;
    }

    public void resetPassword(String token, String newPassword, String confirmPassword) throws SQLException {
        Map<String, String> errors = new LinkedHashMap<>();
        if (ValidationUtil.isBlank(token)) errors.put("token", "Reset token is required.");
        if (!PasswordUtil.isStrong(newPassword)) {
            errors.put("newPassword", "Use 8–72 characters with uppercase, lowercase, digit, and special character.");
        }
        if (newPassword == null || !newPassword.equals(confirmPassword)) {
            errors.put("confirmPassword", "Passwords do not match.");
        }
        if (!errors.isEmpty()) throw AppException.validation("Invalid password reset details.", errors);
        boolean ok = userDao.consumeResetTokenAndChangePassword(TokenUtil.sha256Hex(token.trim()), PasswordUtil.hash(newPassword));
        if (!ok) {
            throw AppException.badRequest("Reset token is invalid or expired.");
        }
    }

    private Map<String, String> validateRegistration(String fullName, String email, String password, String confirmPassword) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (ValidationUtil.isBlank(fullName) || fullName.trim().length() < 2 || fullName.trim().length() > 120) {
            errors.put("fullName", "Full name must be between 2 and 120 characters.");
        }
        if (!ValidationUtil.isValidEmail(email)) {
            errors.put("email", "Enter a valid email address.");
        }
        if (!PasswordUtil.isStrong(password)) {
            errors.put("password", "Use 8–72 characters with uppercase, lowercase, digit, and special character.");
        }
        if (password == null || !password.equals(confirmPassword)) {
            errors.put("confirmPassword", "Password confirmation does not match.");
        }
        return errors;
    }
}

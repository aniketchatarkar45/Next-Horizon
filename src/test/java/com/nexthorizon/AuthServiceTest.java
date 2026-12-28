package com.nexthorizon;

import com.nexthorizon.config.AppConfig;
import com.nexthorizon.dao.AnalyticsDao;
import com.nexthorizon.dao.UserDao;
import com.nexthorizon.exception.AppException;
import com.nexthorizon.service.AuthService;
import com.nexthorizon.service.PasswordResetMailer;
import com.nexthorizon.util.TokenUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTest {

    private static final String TEST_BOOTSTRAP_TOKEN = "unit-test-bootstrap-token-987654";

    @BeforeEach
    void setupConfig() {
        Properties props = new Properties();
        props.setProperty("admin.bootstrap.token", TEST_BOOTSTRAP_TOKEN);
        props.setProperty("app.baseUrl", "http://localhost:8080/next-horizon");
        AppConfig.overridePropertiesForTesting(props);
    }

    @AfterEach
    void clearConfig() {
        AppConfig.overridePropertiesForTesting(new Properties());
    }

    @Test
    void concurrentFirstAdminBootstrapAllowsExactlyOneAdmin() throws Exception {
        InMemoryUserDao userDao = new InMemoryUserDao();
        NoOpAnalyticsDao analyticsDao = new NoOpAnalyticsDao();
        AuthService service = new AuthService(userDao, analyticsDao, new FakeMailer(true, false));

        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger conflicted = new AtomicInteger();

        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            final int idx = i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    service.bootstrapFirstAdmin(
                        "Admin " + idx,
                        "admin" + idx + "@example.org",
                        "StrongPass#1",
                        "StrongPass#1",
                        TEST_BOOTSTRAP_TOKEN
                    );
                    succeeded.incrementAndGet();
                } catch (AppException ex) {
                    if (ex.getStatusCode() == 409) {
                        conflicted.incrementAndGet();
                    } else {
                        throw new AssertionError("Unexpected status " + ex.getStatusCode() + ": " + ex.getMessage());
                    }
                } catch (Exception ex) {
                    throw new RuntimeException(ex);
                }
            }));
        }

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();
        for (Future<?> f : futures) {
            f.get(5, TimeUnit.SECONDS);
        }
        pool.shutdownNow();

        assertEquals(1, succeeded.get());
        assertEquals(threads - 1, conflicted.get());
        assertFalse(service.isAdminBootstrapAvailable());
        assertEquals(1, userDao.adminCount);
    }

    @Test
    void forgotPasswordFailsSafelyWhenSmtpUnconfigured() {
        InMemoryUserDao userDao = new InMemoryUserDao();
        FakeMailer mailer = new FakeMailer(false, false);
        AuthService service = new AuthService(userDao, new NoOpAnalyticsDao(), mailer);

        AppException ex = assertThrows(AppException.class, () -> service.createPasswordReset("learner@example.org"));
        assertEquals(503, ex.getStatusCode());
        assertTrue(userDao.storedTokenHashes.isEmpty());
        assertEquals(0, mailer.sentCount);
    }

    @Test
    void forgotPasswordSendsLinkViaSmtpWithoutExposingRawToken() throws Exception {
        InMemoryUserDao userDao = new InMemoryUserDao();
        userDao.seedActiveUser(101L, "learner@example.org", "Learner User");
        FakeMailer mailer = new FakeMailer(true, false);
        AuthService service = new AuthService(userDao, new NoOpAnalyticsDao(), mailer);

        Map<String, Object> response = service.createPasswordReset("learner@example.org");

        assertEquals(1, mailer.sentCount);
        assertNotNull(mailer.lastResetLink);
        assertTrue(mailer.lastResetLink.startsWith("http://localhost:8080/next-horizon/forgot-password?token="));
        String rawToken = mailer.lastResetLink.substring(mailer.lastResetLink.indexOf("token=") + 6);

        // API response must NEVER contain raw token or reset link
        assertFalse(response.toString().contains(rawToken));
        assertFalse(response.containsKey("token"));

        // DB must store ONLY SHA-256 hash, never raw token
        assertEquals(1, userDao.storedTokenHashes.size());
        assertTrue(userDao.storedTokenHashes.contains(TokenUtil.sha256Hex(rawToken)));
        assertFalse(userDao.storedTokenHashes.contains(rawToken));
    }

    @Test
    void forgotPasswordCleansUpTokenHashWhenSmtpDeliveryFails() {
        InMemoryUserDao userDao = new InMemoryUserDao();
        userDao.seedActiveUser(102L, "learner@example.org", "Learner User");
        FakeMailer mailer = new FakeMailer(true, true);
        AuthService service = new AuthService(userDao, new NoOpAnalyticsDao(), mailer);

        AppException ex = assertThrows(AppException.class, () -> service.createPasswordReset("learner@example.org"));
        assertEquals(503, ex.getStatusCode());
        assertTrue(userDao.storedTokenHashes.isEmpty(), "Failed email delivery must remove orphaned token hash");
    }

    @Test
    void forgotPasswordReturnsGenericMessageForUnknownEmailWithoutSending() throws Exception {
        InMemoryUserDao userDao = new InMemoryUserDao();
        FakeMailer mailer = new FakeMailer(true, false);
        AuthService service = new AuthService(userDao, new NoOpAnalyticsDao(), mailer);

        Map<String, Object> res = service.createPasswordReset("nobody@example.org");
        assertTrue(res.containsKey("message"));
        assertEquals(0, mailer.sentCount);
        assertTrue(userDao.storedTokenHashes.isEmpty());
    }

    private static final class FakeMailer implements PasswordResetMailer {
        private final boolean configured;
        private final boolean failOnSend;
        int sentCount;
        String lastResetLink;

        FakeMailer(boolean configured, boolean failOnSend) {
            this.configured = configured;
            this.failOnSend = failOnSend;
        }

        @Override
        public boolean isConfigured() {
            return configured;
        }

        @Override
        public void sendPasswordResetEmail(String recipientEmail, String recipientName, String resetLink, int expiryMinutes) {
            if (failOnSend) {
                throw AppException.serviceUnavailable("Password recovery email could not be sent right now.");
            }
            sentCount++;
            lastResetLink = resetLink;
        }
    }

    private static final class NoOpAnalyticsDao extends AnalyticsDao {
        @Override
        public void writeAuditLog(Long actorUserId, String actionType, String entityType, Long entityId, String summary) {
            // No-op for unit tests
        }
    }

    private static final class InMemoryUserDao extends UserDao {
        private final AtomicLong seq = new AtomicLong(1);
        private final AtomicBoolean bootstrapInitialized = new AtomicBoolean(false);
        private final Map<String, UserRow> usersByEmail = new ConcurrentHashMap<>();
        final Set<String> storedTokenHashes = ConcurrentHashMap.newKeySet();
        volatile int adminCount = 0;

        void seedActiveUser(long id, String email, String name) {
            usersByEmail.put(email.toLowerCase(Locale.ROOT), new UserRow(id, email, "hash", "USER", true, name));
        }

        @Override
        public boolean isAdminBootstrapAvailable() {
            return !bootstrapInitialized.get() && adminCount == 0;
        }

        @Override
        public boolean emailExists(String email) {
            return usersByEmail.containsKey(email.toLowerCase(Locale.ROOT));
        }

        @Override
        public Optional<UserRow> findByEmail(String email) {
            return Optional.ofNullable(usersByEmail.get(email.toLowerCase(Locale.ROOT)));
        }

        @Override
        public synchronized long createUser(String email, String passwordHash, String fullName, String role) {
            if ("ADMIN".equals(role)) {
                if (bootstrapInitialized.get() || adminCount > 0) {
                    throw new IllegalStateException("ADMIN_ALREADY_EXISTS");
                }
                bootstrapInitialized.set(true);
                adminCount++;
            }
            long id = seq.getAndIncrement();
            usersByEmail.put(email.toLowerCase(Locale.ROOT), new UserRow(id, email, passwordHash, role, true, fullName));
            return id;
        }

        @Override
        public void storePasswordResetToken(long userId, String tokenHash, Instant expiresAt) {
            storedTokenHashes.add(tokenHash);
        }

        @Override
        public void deletePasswordResetByTokenHash(String tokenHash) {
            storedTokenHashes.remove(tokenHash);
        }
    }
}

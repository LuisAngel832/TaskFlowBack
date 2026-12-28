package com.TaskFlow.TaskFlow.security;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;

import com.TaskFlow.TaskFlow.exception.TooManyAttemptsException;

class AuthAttemptLimiterTest {

    private static final String EMAIL = "user@example.com";
    private static final String IP = "203.0.113.7";
    private static final String OTHER_IP = "203.0.113.8";

    private final TestClock clock = new TestClock();
    // 3 fallos por cuenta e IP, 5 por IP y 2 registros por IP, cada 15 minutos
    private final AuthAttemptLimiter limiter = new AuthAttemptLimiter(3, 5, 2, Duration.ofMinutes(15), clock);

    @Test
    void accountIsBlockedAfterItsLimitAndTheWaitIsReported() {
        failLogin(EMAIL, IP, 3);
        clock.advance(Duration.ofMinutes(5).plusMillis(500));

        TooManyAttemptsException error = assertThrows(TooManyAttemptsException.class,
                () -> limiter.countLogin(EMAIL, IP));

        assertEquals(600, error.getRetryAfterSeconds());
        assertEquals("Demasiados intentos. Vuelve a probar en 10 min", error.getMessage());
    }

    @Test
    void blockedAccountCanStillLogInFromAnotherIp() {
        failLogin(EMAIL, IP, 3);

        assertFalse(isLoginAllowed(EMAIL, IP));
        assertTrue(isLoginAllowed(EMAIL, OTHER_IP));
    }

    @Test
    void emailCaseDoesNotGiveExtraAttempts() {
        failLogin(EMAIL, IP, 3);

        assertFalse(isLoginAllowed("USER@example.com", IP));
    }

    @Test
    void ipIsBlockedAfterFailingWithManyAccounts() {
        for (int i = 0; i < 5; i++) {
            failLogin("user" + i + "@example.com", IP, 1);
        }

        assertFalse(isLoginAllowed("another@example.com", IP));
        assertTrue(isLoginAllowed("another@example.com", OTHER_IP));
    }

    @Test
    void rejectedAttemptsNeitherExtendTheBlockNorCountForTheIp() {
        failLogin(EMAIL, IP, 3);
        for (int i = 0; i < 10; i++) {
            assertFalse(isLoginAllowed(EMAIL, IP));
        }
        assertTrue(isLoginAllowed("another@example.com", IP));

        clock.advance(Duration.ofMinutes(15));
        assertTrue(isLoginAllowed(EMAIL, IP));
    }

    @Test
    void successfulLoginsResetTheAccountAndDoNotCountForTheIp() {
        for (int i = 0; i < 20; i++) {
            limiter.countLogin(EMAIL, IP);
            limiter.loginSucceeded(EMAIL, IP);
        }
        failLogin(EMAIL, IP, 3);

        assertFalse(isLoginAllowed(EMAIL, IP));
        assertTrue(isLoginAllowed("another@example.com", IP));
    }

    @Test
    void ownSuccessfulLoginsDoNotResetTheIpFailures() {
        for (int i = 0; i < 4; i++) {
            failLogin("victim" + i + "@example.com", IP, 1);
            limiter.countLogin(EMAIL, IP);
            limiter.loginSucceeded(EMAIL, IP);
        }
        failLogin("victim4@example.com", IP, 1);

        assertFalse(isLoginAllowed("victim5@example.com", IP));
    }

    @Test
    void registrationsAreLimitedPerIpAndDoNotAffectLogins() {
        limiter.countRegistration(IP);
        limiter.countRegistration(IP);

        assertThrows(TooManyAttemptsException.class, () -> limiter.countRegistration(IP));
        assertDoesNotThrow(() -> limiter.countRegistration(OTHER_IP));
        assertTrue(isLoginAllowed(EMAIL, IP));
    }

    @Test
    void simultaneousAttemptsCannotExceedTheLimit() throws Exception {
        List<Callable<Boolean>> attempts = Collections.nCopies(200, () -> isLoginAllowed(EMAIL, IP));
        int allowed = 0;

        try (ExecutorService executor = Executors.newFixedThreadPool(8)) {
            for (Future<Boolean> attempt : executor.invokeAll(attempts)) {
                if (attempt.get()) {
                    allowed++;
                }
            }
        }

        assertEquals(3, allowed);
    }

    @Test
    void oldestCounterIsDiscardedWhenTheMaximumIsReached() {
        failLogin(EMAIL, IP, 3);
        // Cada intento desde una IP nueva crea dos contadores: el de la cuenta y el de la IP
        for (int i = 0; i < AuthAttemptLimiter.MAX_COUNTERS / 2; i++) {
            failLogin(EMAIL, "ip-" + i, 1);
        }

        assertTrue(isLoginAllowed(EMAIL, IP));
    }

    private void failLogin(String email, String ip, int times) {
        for (int i = 0; i < times; i++) {
            limiter.countLogin(email, ip);
        }
    }

    private boolean isLoginAllowed(String email, String ip) {
        try {
            limiter.countLogin(email, ip);
            return true;
        } catch (TooManyAttemptsException e) {
            return false;
        }
    }

    private static class TestClock extends Clock {

        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }
}

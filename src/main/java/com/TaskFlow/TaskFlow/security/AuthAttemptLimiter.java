package com.TaskFlow.TaskFlow.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.TaskFlow.TaskFlow.exception.TooManyAttemptsException;

/**
 * Limita los intentos de login y los registros por ventana de tiempo.
 * Los contadores están en memoria: se borran al reiniciar y cada instancia tiene los suyos.
 */
@Component
public class AuthAttemptLimiter {

    static final int MAX_COUNTERS = 10_000;

    private record Counter(int attempts, Instant expiresAt) {
    }

    private final int loginsPerAccount;

    private final int loginsPerIp;

    private final int registrationsPerIp;

    private final Duration window;

    private final Clock clock;

    // Quedan en orden de caducidad: al superar el máximo se descarta el que caduca antes
    private final Map<String, Counter> counters = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Counter> eldest) {
            return size() > MAX_COUNTERS;
        }
    };

    @Autowired
    public AuthAttemptLimiter(
            @Value("${taskflow.security.attempts.login-per-account:5}") int loginsPerAccount,
            @Value("${taskflow.security.attempts.login-per-ip:30}") int loginsPerIp,
            @Value("${taskflow.security.attempts.register-per-ip:10}") int registrationsPerIp,
            @Value("${taskflow.security.attempts.window-min:15}") long windowMinutes) {
        this(loginsPerAccount, loginsPerIp, registrationsPerIp, Duration.ofMinutes(windowMinutes),
                Clock.systemUTC());
    }

    AuthAttemptLimiter(int loginsPerAccount, int loginsPerIp, int registrationsPerIp, Duration window,
            Clock clock) {
        this.loginsPerAccount = loginsPerAccount;
        this.loginsPerIp = loginsPerIp;
        this.registrationsPerIp = registrationsPerIp;
        this.window = window;
        this.clock = clock;
    }

    /**
     * Debe llamarse antes de comprobar la contraseña: si se contara después,
     * varias peticiones simultáneas podrían superar el límite.
     */
    public synchronized void countLogin(String email, String ip) {
        String accountKey = accountKey(email, ip);
        String ipKey = loginIpKey(ip);

        rejectIfExhausted(accountKey, loginsPerAccount);
        rejectIfExhausted(ipKey, loginsPerIp);
        increment(accountKey);
        increment(ipKey);
    }

    /** Solo cuentan los fallos: un login correcto se descuenta y reinicia el contador de la cuenta. */
    public synchronized void loginSucceeded(String email, String ip) {
        counters.remove(accountKey(email, ip));
        counters.computeIfPresent(loginIpKey(ip),
                (key, counter) -> new Counter(Math.max(0, counter.attempts() - 1), counter.expiresAt()));
    }

    /** Cuentan también los rechazados porque el correo ya existe, para limitar el sondeo de correos. */
    public synchronized void countRegistration(String ip) {
        String key = "register|" + ip;

        rejectIfExhausted(key, registrationsPerIp);
        increment(key);
    }

    private void rejectIfExhausted(String key, int limit) {
        Counter counter = counters.get(key);
        if (counter == null) {
            return;
        }

        Instant now = clock.instant();
        if (!counter.expiresAt().isAfter(now)) {
            counters.remove(key);
        } else if (counter.attempts() >= limit) {
            throw new TooManyAttemptsException(Duration.between(now, counter.expiresAt()));
        }
    }

    private void increment(String key) {
        counters.merge(key, new Counter(1, clock.instant().plus(window)),
                (counter, first) -> new Counter(counter.attempts() + 1, counter.expiresAt()));
    }

    // Incluye la IP para que nadie pueda bloquear desde otra red la cuenta de otra persona
    private static String accountKey(String email, String ip) {
        return "account|" + ip + "|" + email.toLowerCase(Locale.ROOT);
    }

    private static String loginIpKey(String ip) {
        return "login|" + ip;
    }
}

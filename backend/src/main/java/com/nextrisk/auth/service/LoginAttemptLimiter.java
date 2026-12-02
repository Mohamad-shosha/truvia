package com.nextrisk.auth.service;

import com.nextrisk.common.ApiException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Brute-force protection for sign-in (SEC-002): failed attempts are counted per account and per client address
 * in a sliding window. Over the limit, sign-in is refused with 429 until the oldest failure leaves the window.
 * A successful sign-in clears the account's counter. In-memory, so it applies per backend instance.
 */
@Component
public class LoginAttemptLimiter {

    /** 429 with the number of seconds until the next attempt is allowed. */
    public static class TooManyAttemptsException extends ApiException {
        private final long retryAfterSeconds;

        public TooManyAttemptsException(long retryAfterSeconds) {
            super(HttpStatus.TOO_MANY_REQUESTS, "Too many failed sign-in attempts. Try again in "
                    + Math.max(1, (retryAfterSeconds + 59) / 60) + " minute(s).");
            this.retryAfterSeconds = retryAfterSeconds;
        }

        public long getRetryAfterSeconds() {
            return retryAfterSeconds;
        }
    }

    private final int maxPerAccount;
    private final int maxPerAddress;
    private final Duration window;
    private final Clock clock = Clock.systemUTC();
    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();

    public LoginAttemptLimiter(
            @Value("${nextrisk.security.login-limit.max-per-account:5}") int maxPerAccount,
            @Value("${nextrisk.security.login-limit.max-per-address:20}") int maxPerAddress,
            @Value("${nextrisk.security.login-limit.window-minutes:15}") long windowMinutes) {
        this.maxPerAccount = maxPerAccount;
        this.maxPerAddress = maxPerAddress;
        this.window = Duration.ofMinutes(windowMinutes);
    }

    /** Throws {@link TooManyAttemptsException} when either the account or the address is over its limit. */
    public void check(String email, String address) {
        Instant now = clock.instant();
        long wait = Math.max(waitFor("a:" + email, maxPerAccount, now), address == null ? 0 : waitFor("i:" + address, maxPerAddress, now));
        if (wait > 0) {
            throw new TooManyAttemptsException(wait);
        }
    }

    public void recordFailure(String email, String address) {
        Instant now = clock.instant();
        add("a:" + email, now);
        if (address != null) {
            add("i:" + address, now);
        }
    }

    public void recordSuccess(String email) {
        failures.remove("a:" + email);
    }

    /** Clears all counters (used by tests and operations). */
    public void reset() {
        failures.clear();
    }

    private void add(String key, Instant now) {
        Deque<Instant> q = failures.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (q) {
            prune(q, now);
            q.addLast(now);
        }
    }

    private long waitFor(String key, int max, Instant now) {
        Deque<Instant> q = failures.get(key);
        if (q == null) {
            return 0;
        }
        synchronized (q) {
            prune(q, now);
            if (q.size() < max) {
                return 0;
            }
            return Math.max(1, Duration.between(now, q.peekFirst().plus(window)).toSeconds());
        }
    }

    private void prune(Deque<Instant> q, Instant now) {
        Instant cutoff = now.minus(window);
        while (!q.isEmpty() && !q.peekFirst().isAfter(cutoff)) {
            q.pollFirst();
        }
    }
}

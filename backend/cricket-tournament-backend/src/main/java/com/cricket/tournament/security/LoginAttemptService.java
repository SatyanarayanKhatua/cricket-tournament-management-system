package com.cricket.tournament.security;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import org.springframework.stereotype.Service;

/** In-memory brute-force protection: 5 failures lock a user+IP for 15 minutes. */
@Service
public class LoginAttemptService {

    static final int MAX_FAILURES = 5;
    static final long WINDOW_MS = TimeUnit.MINUTES.toMillis(15);

    private static final class Attempt {
        int failures;
        long windowStart;
        long lockedUntil;
    }

    private final ConcurrentHashMap<String, Attempt> attempts = new ConcurrentHashMap<>();

    private static String key(String username, String ip) {
        return username.toLowerCase() + "|" + ip;
    }

    public boolean isLocked(String username, String ip) {
        Attempt a = attempts.get(key(username, ip));
        return a != null && a.lockedUntil > System.currentTimeMillis();
    }

    public void recordFailure(String username, String ip) {
        long now = System.currentTimeMillis();
        attempts.compute(key(username, ip), (k, a) -> {
            if (a == null || now - a.windowStart > WINDOW_MS) {
                a = new Attempt();
                a.windowStart = now;
            }
            a.failures++;
            if (a.failures >= MAX_FAILURES) {
                a.lockedUntil = now + WINDOW_MS;
            }
            return a;
        });
    }

    public void recordSuccess(String username, String ip) {
        attempts.remove(key(username, ip));
    }
}

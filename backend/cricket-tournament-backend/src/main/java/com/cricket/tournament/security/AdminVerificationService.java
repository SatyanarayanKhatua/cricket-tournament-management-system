package com.cricket.tournament.security;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.cricket.tournament.entity.AppUser;
import com.cricket.tournament.enums.UserRole;
import com.cricket.tournament.enums.UserStatus;
import com.cricket.tournament.repository.AppUserRepository;

/**
 * Checks the user ID and password of an administrator for a sensitive action (such as abandoning a
 * match) that a scorer may start but only an administrator may authorise. It shares the login
 * throttling, so the password cannot be guessed here either.
 */
@Service
public class AdminVerificationService {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final LoginAttemptService attempts;

    public AdminVerificationService(AppUserRepository users, PasswordEncoder encoder, LoginAttemptService attempts) {
        this.users = users;
        this.encoder = encoder;
        this.attempts = attempts;
    }

    /** Returns the administrator's user ID, or throws 403 (429 when locked out) if the check fails. */
    public String verify(String username, String password, String clientIp) {

        String name = username == null ? "" : username.trim();

        if (attempts.isLocked(name, clientIp)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many failed attempts. Try again in 15 minutes.");
        }

        AppUser admin = users.findByUsername(name)
                .filter(u -> password != null && encoder.matches(password, u.getPasswordHash()))
                .filter(u -> u.getRole() == UserRole.ADMIN && u.getStatus() == UserStatus.ACTIVE)
                .orElse(null);

        if (admin == null) {
            attempts.recordFailure(name, clientIp);
            // 403, not 401: the caller is logged in; only this extra check failed
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "The administrator user ID or password is not correct");
        }

        attempts.recordSuccess(name, clientIp);
        return admin.getUsername();
    }
}

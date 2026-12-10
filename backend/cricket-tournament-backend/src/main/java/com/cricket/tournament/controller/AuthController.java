package com.cricket.tournament.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.cricket.tournament.dto.AuthRequest;
import com.cricket.tournament.dto.AuthResponse;
import com.cricket.tournament.dto.ChangePasswordRequest;
import com.cricket.tournament.dto.RefreshRequest;
import com.cricket.tournament.entity.AppUser;
import com.cricket.tournament.enums.UserRole;
import com.cricket.tournament.enums.UserStatus;
import com.cricket.tournament.repository.AppUserRepository;
import com.cricket.tournament.security.JwtService;
import com.cricket.tournament.security.LoginAttemptService;

import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final LoginAttemptService attempts;

    public AuthController(AppUserRepository users, PasswordEncoder encoder,
            JwtService jwt, LoginAttemptService attempts) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.attempts = attempts;
    }

    // Public registration creates a SCORER account that an admin must approve.
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> register(@Valid @RequestBody AuthRequest request) {

        String username = request.getUsername().trim();

        if (users.existsByUsername(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Username is already taken");
        }

        users.save(new AppUser(username, encoder.encode(request.getPassword()),
                UserRole.SCORER, UserStatus.PENDING));

        return Map.of("username", username,
                "status", UserStatus.PENDING.name(),
                "message", "Registration received. An administrator must approve your account before you can log in.");
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody AuthRequest request,
            HttpServletRequest http) {

        String username = request.getUsername().trim();
        String ip = http.getRemoteAddr();

        if (attempts.isLocked(username, ip)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many failed login attempts. Try again in 15 minutes.");
        }

        AppUser user = users.findByUsername(username)
                .filter(u -> encoder.matches(request.getPassword(), u.getPasswordHash()))
                .orElse(null);

        if (user == null) {
            attempts.recordFailure(username, ip);
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }

        attempts.recordSuccess(username, ip);

        if (user.getStatus() == UserStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Your account is awaiting administrator approval");
        }
        if (user.getStatus() == UserStatus.DISABLED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Your account has been disabled");
        }

        return tokensFor(user);
    }

    // Exchange a refresh token for a new access token.
    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshRequest request) {

        Claims claims = jwt.parse(request.getRefreshToken());

        if (claims == null || !JwtService.REFRESH.equals(claims.get("typ", String.class))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Invalid or expired refresh token");
        }

        AppUser user = users.findByUsername(claims.getSubject()).orElse(null);
        Integer version = claims.get("ver", Integer.class);

        if (user == null || user.getStatus() != UserStatus.ACTIVE
                || version == null || version != user.getTokenVersion()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Invalid or expired refresh token");
        }

        return new AuthResponse(jwt.generateAccessToken(user),
                request.getRefreshToken(), jwt.accessSeconds(),
                user.getUsername(), user.getRole().name());
    }

    // Invalidate every token issued to the current user.
    @PostMapping("/logout")
    @Transactional
    public Map<String, String> logout(Authentication auth) {
        AppUser user = current(auth);
        user.setTokenVersion(user.getTokenVersion() + 1);
        users.save(user);
        return Map.of("message", "Logged out");
    }

    @PostMapping("/change-password")
    @Transactional
    public AuthResponse changePassword(Authentication auth,
            @Valid @RequestBody ChangePasswordRequest request) {

        AppUser user = current(auth);

        if (!encoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Current password is incorrect");
        }

        user.setPasswordHash(encoder.encode(request.getNewPassword()));
        user.setTokenVersion(user.getTokenVersion() + 1);
        users.save(user);

        // Old tokens are now invalid; hand back fresh ones.
        return tokensFor(user);
    }

    private AppUser current(Authentication auth) {
        return users.findByUsername(String.valueOf(auth.getPrincipal()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Unknown user"));
    }

    private AuthResponse tokensFor(AppUser user) {
        return new AuthResponse(jwt.generateAccessToken(user),
                jwt.generateRefreshToken(user), jwt.accessSeconds(),
                user.getUsername(), user.getRole().name());
    }
}

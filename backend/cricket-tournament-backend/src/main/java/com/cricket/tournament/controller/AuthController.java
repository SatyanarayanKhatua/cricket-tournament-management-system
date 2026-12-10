package com.cricket.tournament.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.cricket.tournament.dto.AuthRequest;
import com.cricket.tournament.dto.AuthResponse;
import com.cricket.tournament.entity.AppUser;
import com.cricket.tournament.enums.UserRole;
import com.cricket.tournament.repository.AppUserRepository;
import com.cricket.tournament.security.JwtService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthController(AppUserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    // Public registration always creates a SCORER; admins are seeded.
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse register(@Valid @RequestBody AuthRequest request) {

        String username = request.getUsername().trim();

        if (users.existsByUsername(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Username is already taken");
        }

        AppUser user = users.save(new AppUser(
                username, encoder.encode(request.getPassword()), UserRole.SCORER));

        return new AuthResponse(
                jwt.generateToken(user.getUsername(), user.getRole().name()),
                user.getUsername(), user.getRole().name());
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody AuthRequest request) {

        AppUser user = users.findByUsername(request.getUsername().trim())
                .filter(u -> encoder.matches(request.getPassword(), u.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Invalid username or password"));

        return new AuthResponse(
                jwt.generateToken(user.getUsername(), user.getRole().name()),
                user.getUsername(), user.getRole().name());
    }
}

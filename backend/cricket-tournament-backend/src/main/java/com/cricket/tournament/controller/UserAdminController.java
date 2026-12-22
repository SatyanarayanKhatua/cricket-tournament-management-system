package com.cricket.tournament.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import com.cricket.tournament.dto.AdminCreateUserRequest;
import com.cricket.tournament.dto.ResetPasswordRequest;
import com.cricket.tournament.dto.UserResponse;
import com.cricket.tournament.dto.UserUpdateRequest;
import com.cricket.tournament.entity.AppUser;
import com.cricket.tournament.enums.UserRole;
import com.cricket.tournament.enums.UserStatus;
import com.cricket.tournament.repository.AppUserRepository;

import jakarta.validation.Valid;

/** Admin-only user management (secured under /api/admin/**). */
@RestController
@RequestMapping("/api/admin/users")
public class UserAdminController {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;

    public UserAdminController(AppUserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @GetMapping
    public List<UserResponse> list() {
        return users.findAll().stream().map(UserResponse::new).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody AdminCreateUserRequest request) {
        String username = request.getUsername().trim();
        if (users.existsByUsername(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username is already taken");
        }
        return new UserResponse(users.save(new AppUser(username,
                encoder.encode(request.getPassword()), request.getRole(), UserStatus.ACTIVE)));
    }

    // Approve, disable or change the role of a user.
    @PatchMapping("/{id}")
    @Transactional
    public UserResponse update(@PathVariable Long id,
            @RequestBody UserUpdateRequest request, Authentication auth) {

        AppUser user = find(id);
        boolean self = user.getUsername().equals(auth.getPrincipal());

        UserRole newRole = request.getRole() != null ? request.getRole() : user.getRole();
        UserStatus newStatus = request.getStatus() != null ? request.getStatus() : user.getStatus();

        boolean loses = user.getRole() == UserRole.ADMIN && user.getStatus() == UserStatus.ACTIVE
                && (newRole != UserRole.ADMIN || newStatus != UserStatus.ACTIVE);
        if (loses && self) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "You cannot remove your own admin access");
        }
        if (loses && users.countByRoleAndStatus(UserRole.ADMIN, UserStatus.ACTIVE) <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "There must be at least one active admin");
        }

        if (newRole != user.getRole() || newStatus != user.getStatus()) {
            user.setTokenVersion(user.getTokenVersion() + 1); // force re-login
        }
        user.setRole(newRole);
        user.setStatus(newStatus);
        return new UserResponse(users.save(user));
    }

    @PostMapping("/{id}/reset-password")
    @Transactional
    public UserResponse resetPassword(@PathVariable Long id,
            @Valid @RequestBody ResetPasswordRequest request) {
        AppUser user = find(id);
        user.setPasswordHash(encoder.encode(request.getNewPassword()));
        user.setTokenVersion(user.getTokenVersion() + 1);
        return new UserResponse(users.save(user));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Authentication auth) {
        AppUser user = find(id);
        if (user.getUsername().equals(auth.getPrincipal())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You cannot delete yourself");
        }
        if (user.getRole() == UserRole.ADMIN && user.getStatus() == UserStatus.ACTIVE
                && users.countByRoleAndStatus(UserRole.ADMIN, UserStatus.ACTIVE) <= 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "There must be at least one active admin");
        }
        users.delete(user);
    }

    private AppUser find(Long id) {
        return users.findById(id).orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "User not found with ID: " + id));
    }
}

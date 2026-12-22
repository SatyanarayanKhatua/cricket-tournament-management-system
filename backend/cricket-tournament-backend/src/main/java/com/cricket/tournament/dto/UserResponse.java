package com.cricket.tournament.dto;

import java.time.LocalDateTime;

import com.cricket.tournament.entity.AppUser;

public class UserResponse {

    private final Long id;
    private final String username;
    private final String role;
    private final String status;
    private final LocalDateTime createdAt;

    public UserResponse(AppUser user) {
        this.id = user.getId();
        this.username = user.getUsername();
        this.role = user.getRole().name();
        this.status = user.getStatus().name();
        this.createdAt = user.getCreatedAt();
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getRole() { return role; }
    public String getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}

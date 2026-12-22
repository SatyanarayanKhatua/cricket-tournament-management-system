package com.cricket.tournament.dto;

import com.cricket.tournament.enums.UserRole;
import com.cricket.tournament.enums.UserStatus;

public class UserUpdateRequest {

    private UserRole role;
    private UserStatus status;

    public UserRole getRole() { return role; }
    public void setRole(UserRole role) { this.role = role; }
    public UserStatus getStatus() { return status; }
    public void setStatus(UserStatus status) { this.status = status; }
}

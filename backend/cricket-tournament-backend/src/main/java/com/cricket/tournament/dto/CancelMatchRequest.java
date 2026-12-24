package com.cricket.tournament.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Cancelling (abandoning) a match needs a reason and the credentials of an administrator. */
public class CancelMatchRequest {

    @NotBlank(message = "A reason is required")
    @Size(min = 3, max = 200, message = "The reason must be between 3 and 200 characters")
    private String reason;

    @NotBlank(message = "The administrator user ID is required")
    @Size(max = 50, message = "The user ID is too long")
    private String adminUsername;

    @NotBlank(message = "The administrator password is required")
    @Size(max = 100, message = "The password is too long")
    private String adminPassword;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getAdminUsername() { return adminUsername; }
    public void setAdminUsername(String adminUsername) { this.adminUsername = adminUsername; }
    public String getAdminPassword() { return adminPassword; }
    public void setAdminPassword(String adminPassword) { this.adminPassword = adminPassword; }
}

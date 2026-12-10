package com.cricket.tournament.dto;

import jakarta.validation.constraints.Size;

public class CancelMatchRequest {

    @Size(max = 200, message = "Reason cannot exceed 200 characters")
    private String reason;

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}

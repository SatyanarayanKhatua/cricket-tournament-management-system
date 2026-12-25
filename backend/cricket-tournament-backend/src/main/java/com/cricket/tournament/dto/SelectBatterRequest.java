package com.cricket.tournament.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public class SelectBatterRequest {

    @NotNull(message = "Batter ID is required")
    @Positive(message = "Batter ID must be positive")
    private Long batterId;

    public SelectBatterRequest() {
    }

    public Long getBatterId() {
        return batterId;
    }

    public void setBatterId(Long batterId) {
        this.batterId = batterId;
    }
}

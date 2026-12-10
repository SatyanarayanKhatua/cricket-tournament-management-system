package com.cricket.tournament.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public class PlayerOfMatchRequest {

    @NotNull(message = "Player ID is required")
    @Positive(message = "Player ID must be positive")
    private Long playerId;

    public Long getPlayerId() { return playerId; }
    public void setPlayerId(Long v) { this.playerId = v; }
}

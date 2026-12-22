package com.cricket.tournament.dto;

import com.cricket.tournament.enums.TossDecision;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public class TossRequest {

    @NotNull(message = "Toss winner team ID is required")
    @Positive(message = "Toss winner team ID must be positive")
    private Long winnerTeamId;

    @NotNull(message = "Toss decision is required (BAT or BOWL)")
    private TossDecision decision;

    public Long getWinnerTeamId() { return winnerTeamId; }
    public void setWinnerTeamId(Long v) { this.winnerTeamId = v; }
    public TossDecision getDecision() { return decision; }
    public void setDecision(TossDecision v) { this.decision = v; }
}

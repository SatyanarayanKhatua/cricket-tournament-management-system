package com.cricket.tournament.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public class SubstitutionRequest {

    @NotNull(message = "Team ID is required")
    @Positive(message = "Team ID must be positive")
    private Long teamId;

    @NotNull(message = "Outgoing player ID is required")
    @Positive(message = "Outgoing player ID must be positive")
    private Long outPlayerId;

    @NotNull(message = "Incoming player ID is required")
    @Positive(message = "Incoming player ID must be positive")
    private Long inPlayerId;

    @NotBlank(message = "Reason is required (CONCUSSION, INJURY or OTHER)")
    private String reason;

    public Long getTeamId() { return teamId; }
    public void setTeamId(Long v) { this.teamId = v; }
    public Long getOutPlayerId() { return outPlayerId; }
    public void setOutPlayerId(Long v) { this.outPlayerId = v; }
    public Long getInPlayerId() { return inPlayerId; }
    public void setInPlayerId(Long v) { this.inPlayerId = v; }
    public String getReason() { return reason; }
    public void setReason(String v) { this.reason = v; }
}

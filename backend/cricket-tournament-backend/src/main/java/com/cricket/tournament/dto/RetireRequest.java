package com.cricket.tournament.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** A batter leaves the crease between balls (retired hurt or retired out). */
public class RetireRequest {

    @NotNull(message = "Batter ID is required")
    @Positive(message = "Batter ID must be positive")
    private Long batterId;

    @NotBlank(message = "Retirement type is required (RETIRED_HURT or RETIRED_OUT)")
    private String type;

    @Positive(message = "Incoming batter ID must be positive")
    private Long incomingBatterId;

    private String commentary;

    public Long getBatterId() { return batterId; }
    public void setBatterId(Long v) { this.batterId = v; }
    public String getType() { return type; }
    public void setType(String v) { this.type = v; }
    public Long getIncomingBatterId() { return incomingBatterId; }
    public void setIncomingBatterId(Long v) { this.incomingBatterId = v; }
    public String getCommentary() { return commentary; }
    public void setCommentary(String v) { this.commentary = v; }
}

package com.cricket.tournament.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class PlayoffRequest {

    @NotNull(message = "Match date and time are required")
    private LocalDateTime matchDateTime;

    @NotBlank(message = "Venue is required")
    private String venue;

    private Integer scheduledOvers;

    public LocalDateTime getMatchDateTime() { return matchDateTime; }
    public void setMatchDateTime(LocalDateTime v) { this.matchDateTime = v; }
    public String getVenue() { return venue; }
    public void setVenue(String v) { this.venue = v; }
    public Integer getScheduledOvers() { return scheduledOvers; }
    public void setScheduledOvers(Integer v) { this.scheduledOvers = v; }
}

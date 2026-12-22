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

    // Who plays whom. Left out, the pairs are seeded from the standings.
    private java.util.List<@jakarta.validation.Valid Pairing> pairings;

    public static class Pairing {
        @NotNull(message = "Choose both teams")
        private Long team1Id;
        @NotNull(message = "Choose both teams")
        private Long team2Id;

        public Long getTeam1Id() { return team1Id; }
        public void setTeam1Id(Long v) { this.team1Id = v; }
        public Long getTeam2Id() { return team2Id; }
        public void setTeam2Id(Long v) { this.team2Id = v; }
    }

    public java.util.List<Pairing> getPairings() { return pairings; }
    public void setPairings(java.util.List<Pairing> v) { this.pairings = v; }

    public LocalDateTime getMatchDateTime() { return matchDateTime; }
    public void setMatchDateTime(LocalDateTime v) { this.matchDateTime = v; }
    public String getVenue() { return venue; }
    public void setVenue(String v) { this.venue = v; }
    public Integer getScheduledOvers() { return scheduledOvers; }
    public void setScheduledOvers(Integer v) { this.scheduledOvers = v; }
}

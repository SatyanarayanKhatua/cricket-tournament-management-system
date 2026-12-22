package com.cricket.tournament.dto;

import java.util.List;

import jakarta.validation.constraints.NotNull;

public class PlayingXiRequest {

    @NotNull(message = "team1PlayerIds is required")
    private List<Long> team1PlayerIds;

    @NotNull(message = "team2PlayerIds is required")
    private List<Long> team2PlayerIds;

    public List<Long> getTeam1PlayerIds() { return team1PlayerIds; }
    public void setTeam1PlayerIds(List<Long> v) { this.team1PlayerIds = v; }
    public List<Long> getTeam2PlayerIds() { return team2PlayerIds; }
    public void setTeam2PlayerIds(List<Long> v) { this.team2PlayerIds = v; }
}

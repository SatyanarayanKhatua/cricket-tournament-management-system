package com.cricket.tournament.dto;

import java.time.LocalDate;

import com.cricket.tournament.entity.Tournament;

public class TournamentResponse {

    private final Long id;
    private final String name;
    private final String location;
    private final String format;
    private final LocalDate startDate;
    private final LocalDate endDate;

    private String status = "UPCOMING";
    private boolean playoffsEnabled;
    private Long championTeamId;
    private String championTeamName;

    public boolean isPlayoffsEnabled() { return playoffsEnabled; }
    public Long getChampionTeamId() { return championTeamId; }
    public String getChampionTeamName() { return championTeamName; }

    public TournamentResponse withChampion(Long teamId, String teamName) {
        this.championTeamId = teamId;
        this.championTeamName = teamName;
        return this;
    }

    public String getStatus() { return status; }

    public TournamentResponse withStatus(String status) {
        this.status = status;
        return this;
    }

    public TournamentResponse(Tournament tournament) {
        this.id = tournament.getId();
        this.name = tournament.getName();
        this.location = tournament.getLocation();
        this.format = tournament.getFormat();
        this.startDate = tournament.getStartDate();
        this.endDate = tournament.getEndDate();
        this.playoffsEnabled = tournament.isPlayoffsEnabled();
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getLocation() { return location; }
    public String getFormat() { return format; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
}

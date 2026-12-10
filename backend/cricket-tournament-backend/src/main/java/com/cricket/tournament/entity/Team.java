package com.cricket.tournament.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

@Entity
@Table(
    name = "teams",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_team_name_tournament",
            columnNames = {"name", "tournament_id"}
        )
    }
)
public class Team {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Team name is required")
    @Size(max = 100, message = "Team name cannot exceed 100 characters")
    private String name;

    @NotBlank(message = "Team short name is required")
    @Size(max = 10, message = "Team short name cannot exceed 10 characters")
    private String shortName;

    @NotBlank(message = "Team home city is required")
    private String homeCity;

    @NotNull(message = "Tournament ID is required")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tournament_id", nullable = false)
    private Tournament tournament;

    @PositiveOrZero(message = "Matches played cannot be negative")
    private int matchesPlayed = 0;

    @PositiveOrZero(message = "Matches won cannot be negative")
    private int matchesWon = 0;

    // Standings: win = 2 points; tie, draw and no result = 1 point each.
    @jakarta.persistence.Column(columnDefinition = "integer default 0 not null")
    private int matchesLost = 0;
    @jakarta.persistence.Column(columnDefinition = "integer default 0 not null")
    private int matchesTied = 0;
    @jakarta.persistence.Column(columnDefinition = "integer default 0 not null")
    private int matchesDrawn = 0;
    @jakarta.persistence.Column(columnDefinition = "integer default 0 not null")
    private int noResults = 0;
    @jakarta.persistence.Column(columnDefinition = "integer default 0 not null")
    private int points = 0;

    // Net run rate inputs (limited-overs matches only)
    @jakarta.persistence.Column(columnDefinition = "integer default 0 not null")
    private int runsScored = 0;
    @jakarta.persistence.Column(columnDefinition = "integer default 0 not null")
    private int ballsFaced = 0;
    @jakarta.persistence.Column(columnDefinition = "integer default 0 not null")
    private int runsConceded = 0;
    @jakarta.persistence.Column(columnDefinition = "integer default 0 not null")
    private int ballsBowled = 0;

    public Team() {
    }

    public int getMatchesLost() { return matchesLost; }
    public void setMatchesLost(int v) { this.matchesLost = v; }
    public int getMatchesTied() { return matchesTied; }
    public void setMatchesTied(int v) { this.matchesTied = v; }
    public int getMatchesDrawn() { return matchesDrawn; }
    public void setMatchesDrawn(int v) { this.matchesDrawn = v; }
    public int getNoResults() { return noResults; }
    public void setNoResults(int v) { this.noResults = v; }
    public int getPoints() { return points; }
    public void setPoints(int v) { this.points = v; }
    public int getRunsScored() { return runsScored; }
    public void setRunsScored(int v) { this.runsScored = v; }
    public int getBallsFaced() { return ballsFaced; }
    public void setBallsFaced(int v) { this.ballsFaced = v; }
    public int getRunsConceded() { return runsConceded; }
    public void setRunsConceded(int v) { this.runsConceded = v; }
    public int getBallsBowled() { return ballsBowled; }
    public void setBallsBowled(int v) { this.ballsBowled = v; }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getShortName() {
        return shortName;
    }

    public void setShortName(String shortName) {
        this.shortName = shortName;
    }

    public String getHomeCity() {
        return homeCity;
    }

    public void setHomeCity(String homeCity) {
        this.homeCity = homeCity;
    }

    public Tournament getTournament() {
        return tournament;
    }

    public void setTournament(Tournament tournament) {
        this.tournament = tournament;
    }

    public int getMatchesPlayed() {
        return matchesPlayed;
    }

    public void setMatchesPlayed(int matchesPlayed) {
        this.matchesPlayed = matchesPlayed;
    }

    public int getMatchesWon() {
        return matchesWon;
    }

    public void setMatchesWon(int matchesWon) {
        this.matchesWon = matchesWon;
    }
}
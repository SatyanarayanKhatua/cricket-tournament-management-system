package com.cricket.tournament.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * A player named in a team's XI for one match. `playing` becomes false when
 * the player is substituted out (they cannot return); a substitute who comes
 * in gets a row with playing = true.
 */
@Entity
@Table(name = "match_players",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_match_player", columnNames = {"match_id", "player_id"}))
public class MatchPlayer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_id", nullable = false)
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false)
    private Player player;

    @Column(nullable = false)
    private boolean playing = true;

    // Set for a player who came in as a substitute (e.g. CONCUSSION, INJURY).
    @Column(length = 30)
    private String substituteReason;

    public MatchPlayer() {
    }

    public MatchPlayer(Match match, Team team, Player player) {
        this.match = match;
        this.team = team;
        this.player = player;
    }

    public Long getId() { return id; }
    public Match getMatch() { return match; }
    public Team getTeam() { return team; }
    public Player getPlayer() { return player; }
    public boolean isPlaying() { return playing; }
    public void setPlaying(boolean playing) { this.playing = playing; }
    public String getSubstituteReason() { return substituteReason; }
    public void setSubstituteReason(String substituteReason) { this.substituteReason = substituteReason; }
}

package com.cricket.tournament.entity;

import java.time.LocalDateTime;
import jakarta.persistence.Column;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import com.cricket.tournament.enums.MatchStatus;
import com.cricket.tournament.enums.ResultType;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@Entity
@Table(name = "matches")
public class Match {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Match name is required")
    @Size(max = 150, message = "Match name cannot exceed 150 characters")
    private String matchName;

    @NotBlank(message = "Match format is required")
    private String format;

    @NotBlank(message = "Venue is required")
    private String venue;

    @NotNull(message = "Match date and time are required")
    private LocalDateTime matchDateTime;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MatchStatus status = MatchStatus.SCHEDULED;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tournament_id", nullable = false)
    private Tournament tournament;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team1_id", nullable = false)
    private Team team1;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team2_id", nullable = false)
    private Team team2;
    
    private Integer scheduledOvers;

    private Integer currentOvers;

    private String oversRevisionReason;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "winner_team_id")
    private Team winner;

    @Enumerated(EnumType.STRING)
    @Column(name = "result_type", length = 50)
    private ResultType resultType;

    @Column(name = "result_summary", length = 255)
    private String resultSummary;

    // Set when a match is abandoned: why, and the administrator who authorised it
    @Column(name = "cancel_reason", length = 200)
    private String cancelReason;

    @Column(name = "cancelled_by", length = 50)
    private String cancelledBy;

    // True once the scorer has closed the finished match: nothing can be undone after that
    @Column(name = "result_locked", nullable = false)
    private boolean resultLocked = false;

    // FR-21: configurable rules, locked once the match leaves SCHEDULED
    @Column(name = "max_overs_per_bowler")
    private Integer maxOversPerBowler;

    @Column(name = "consecutive_over_restriction", nullable = false,
            columnDefinition = "boolean default true")
    private boolean consecutiveOverRestriction = true;

    @Column(name = "custom_rules", length = 500)
    private String customRules;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "varchar(20) default 'LEAGUE'")
    private com.cricket.tournament.enums.MatchStage stage =
            com.cricket.tournament.enums.MatchStage.LEAGUE;

    // Test matches: length in days (1-5), and where the match has got to.
    private Integer scheduledDays;

    @Column(name = "current_day", nullable = false, columnDefinition = "integer default 1")
    private int currentDay = 1;

    @Column(name = "current_session", nullable = false, columnDefinition = "integer default 1")
    private int currentSession = 1;

    // Target set by the umpires (e.g. from official DLS software) for the chase.
    private Integer revisedTarget;

    public com.cricket.tournament.enums.MatchStage getStage() { return stage; }
    public void setStage(com.cricket.tournament.enums.MatchStage stage) { this.stage = stage; }
    public Integer getScheduledDays() { return scheduledDays; }
    public void setScheduledDays(Integer scheduledDays) { this.scheduledDays = scheduledDays; }
    public int getCurrentDay() { return currentDay; }
    public void setCurrentDay(int currentDay) { this.currentDay = currentDay; }
    public int getCurrentSession() { return currentSession; }
    public void setCurrentSession(int currentSession) { this.currentSession = currentSession; }
    public Integer getRevisedTarget() { return revisedTarget; }
    public void setRevisedTarget(Integer revisedTarget) { this.revisedTarget = revisedTarget; }

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "toss_winner_team_id")
    private Team tossWinner;

    @Enumerated(EnumType.STRING)
    @Column(name = "toss_decision", length = 10)
    private com.cricket.tournament.enums.TossDecision tossDecision;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "player_of_match_id")
    private Player playerOfTheMatch;

    public Team getTossWinner() { return tossWinner; }
    public void setTossWinner(Team tossWinner) { this.tossWinner = tossWinner; }
    public com.cricket.tournament.enums.TossDecision getTossDecision() { return tossDecision; }
    public void setTossDecision(com.cricket.tournament.enums.TossDecision d) { this.tossDecision = d; }
    public Player getPlayerOfTheMatch() { return playerOfTheMatch; }
    public void setPlayerOfTheMatch(Player p) { this.playerOfTheMatch = p; }

    // Test matches: the side that led by 200+ runs made the other side follow on.
    @Column(name = "follow_on_enforced", nullable = false,
            columnDefinition = "boolean default false")
    private boolean followOnEnforced = false;

    public boolean isFollowOnEnforced() {
        return followOnEnforced;
    }

    public void setFollowOnEnforced(boolean followOnEnforced) {
        this.followOnEnforced = followOnEnforced;
    }

    // A tied limited-overs match is settled by a super over when enabled.
    @Column(name = "super_over_enabled", nullable = false,
            columnDefinition = "boolean default false")
    private boolean superOverEnabled = false;

    public boolean isSuperOverEnabled() {
        return superOverEnabled;
    }

    public void setSuperOverEnabled(boolean superOverEnabled) {
        this.superOverEnabled = superOverEnabled;
    }

    public Match() {
    }

    public Integer getMaxOversPerBowler() {
        return maxOversPerBowler;
    }

    public void setMaxOversPerBowler(Integer maxOversPerBowler) {
        this.maxOversPerBowler = maxOversPerBowler;
    }

    public boolean isConsecutiveOverRestriction() {
        return consecutiveOverRestriction;
    }

    public void setConsecutiveOverRestriction(boolean consecutiveOverRestriction) {
        this.consecutiveOverRestriction = consecutiveOverRestriction;
    }

    public String getCustomRules() {
        return customRules;
    }

    public void setCustomRules(String customRules) {
        this.customRules = customRules;
    }

    public Long getId() {
        return id;
    }

    public String getMatchName() {
        return matchName;
    }

    public void setMatchName(String matchName) {
        this.matchName = matchName;
    }

    public String getFormat() {
        return format;
    }

    public void setFormat(String format) {
        this.format = format;
    }

    public String getVenue() {
        return venue;
    }

    public void setVenue(String venue) {
        this.venue = venue;
    }

    public LocalDateTime getMatchDateTime() {
        return matchDateTime;
    }

    public void setMatchDateTime(LocalDateTime matchDateTime) {
        this.matchDateTime = matchDateTime;
    }

    public MatchStatus getStatus() {
        return status;
    }

    public void setStatus(MatchStatus status) {
        this.status = status;
    }

    public Tournament getTournament() {
        return tournament;
    }

    public void setTournament(Tournament tournament) {
        this.tournament = tournament;
    }

    public Team getTeam1() {
        return team1;
    }

    public void setTeam1(Team team1) {
        this.team1 = team1;
    }

    public Team getTeam2() {
        return team2;
    }

    public void setTeam2(Team team2) {
        this.team2 = team2;
    }
    
    public Integer getScheduledOvers() {
        return scheduledOvers;
    }

    public void setScheduledOvers(Integer scheduledOvers) {
        this.scheduledOvers = scheduledOvers;
    }

    public Integer getCurrentOvers() {
        return currentOvers;
    }

    public void setCurrentOvers(Integer currentOvers) {
        this.currentOvers = currentOvers;
    }

    public String getOversRevisionReason() {
        return oversRevisionReason;
    }

    public void setOversRevisionReason(String oversRevisionReason) {
        this.oversRevisionReason = oversRevisionReason;
    }
    
    public Team getWinner() {
        return winner;
    }

    public void setWinner(Team winner) {
        this.winner = winner;
    }

    public ResultType getResultType() {
        return resultType;
    }

    public void setResultType(ResultType resultType) {
        this.resultType = resultType;
    }

    public String getResultSummary() {
        return resultSummary;
    }

    public void setResultSummary(String resultSummary) {
        this.resultSummary = resultSummary;
    }

    public String getCancelReason() { return cancelReason; }
    public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
    public boolean isResultLocked() { return resultLocked; }
    public void setResultLocked(boolean resultLocked) { this.resultLocked = resultLocked; }
    public String getCancelledBy() { return cancelledBy; }
    public void setCancelledBy(String cancelledBy) { this.cancelledBy = cancelledBy; }
}
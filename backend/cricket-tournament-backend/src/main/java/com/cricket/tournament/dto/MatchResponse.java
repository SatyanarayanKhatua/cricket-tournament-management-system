package com.cricket.tournament.dto;

import java.time.LocalDateTime;

public class MatchResponse {

    private Long id;
    private String matchName;
    private String format;
    private String venue;
    private LocalDateTime matchDateTime;
    private String status;

    private Long tournamentId;
    private String tournamentName;

    private Long team1Id;
    private String team1Name;

    private Long team2Id;
    private String team2Name;

    private Integer scheduledOvers;
    private Integer currentOvers;
    private String oversRevisionReason;
    
    private Long winnerTeamId;
    private String winnerTeamName;
    private String resultType;
    private String resultSummary;
    private String cancelReason;
    private boolean resultLocked;

    private Integer maxOversPerBowler;
    private boolean consecutiveOverRestriction;
    private String customRules;
    private boolean superOverEnabled;
    private boolean followOnEnforced;
    private String stage;
    private Integer scheduledDays;
    private Integer currentDay;
    private Integer currentSession;
    private Integer revisedTarget;

    public String getStage() { return stage; }
    public Integer getScheduledDays() { return scheduledDays; }
    public Integer getCurrentDay() { return currentDay; }
    public Integer getCurrentSession() { return currentSession; }
    public Integer getRevisedTarget() { return revisedTarget; }

    public void setSchedule(String stage, Integer scheduledDays, Integer day,
            Integer session, Integer revisedTarget) {
        this.stage = stage;
        this.scheduledDays = scheduledDays;
        this.currentDay = day;
        this.currentSession = session;
        this.revisedTarget = revisedTarget;
    }

    private Long tossWinnerTeamId;
    private String tossWinnerTeamName;
    private String tossDecision;
    private Long playerOfTheMatchId;
    private String playerOfTheMatchName;

    public Long getTossWinnerTeamId() { return tossWinnerTeamId; }
    public String getTossWinnerTeamName() { return tossWinnerTeamName; }
    public String getTossDecision() { return tossDecision; }
    public Long getPlayerOfTheMatchId() { return playerOfTheMatchId; }
    public String getPlayerOfTheMatchName() { return playerOfTheMatchName; }

    public void setToss(Long teamId, String teamName, String decision) {
        this.tossWinnerTeamId = teamId;
        this.tossWinnerTeamName = teamName;
        this.tossDecision = decision;
    }

    public void setPlayerOfTheMatch(Long id, String name) {
        this.playerOfTheMatchId = id;
        this.playerOfTheMatchName = name;
    }

    public boolean isSuperOverEnabled() { return superOverEnabled; }
    public void setSuperOverEnabled(boolean v) { this.superOverEnabled = v; }
    public boolean isFollowOnEnforced() { return followOnEnforced; }
    public void setFollowOnEnforced(boolean v) { this.followOnEnforced = v; }

    public MatchResponse() {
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

    public MatchResponse(
            Long id,
            String matchName,
            String format,
            String venue,
            LocalDateTime matchDateTime,
            String status,
            Long tournamentId,
            String tournamentName,
            Long team1Id,
            String team1Name,
            Long team2Id,
            String team2Name,
            Integer scheduledOvers,
            Integer currentOvers,
            String oversRevisionReason,
            Long winnerTeamId,
            String winnerTeamName,
            String resultType,
            String resultSummary) {

        this.id = id;
        this.matchName = matchName;
        this.format = format;
        this.venue = venue;
        this.matchDateTime = matchDateTime;
        this.status = status;
        this.tournamentId = tournamentId;
        this.tournamentName = tournamentName;
        this.team1Id = team1Id;
        this.team1Name = team1Name;
        this.team2Id = team2Id;
        this.team2Name = team2Name;
        this.scheduledOvers = scheduledOvers;
        this.currentOvers = currentOvers;
        this.oversRevisionReason = oversRevisionReason;
        this.winnerTeamId = winnerTeamId;
        this.winnerTeamName = winnerTeamName;
        this.resultType = resultType;
        this.resultSummary = resultSummary;
    }

    public Long getId() {
        return id;
    }

    public String getMatchName() {
        return matchName;
    }

    public String getFormat() {
        return format;
    }

    public String getVenue() {
        return venue;
    }

    public LocalDateTime getMatchDateTime() {
        return matchDateTime;
    }

    public String getStatus() {
        return status;
    }

    public Long getTournamentId() {
        return tournamentId;
    }

    public String getTournamentName() {
        return tournamentName;
    }

    public Long getTeam1Id() {
        return team1Id;
    }

    public String getTeam1Name() {
        return team1Name;
    }

    public Long getTeam2Id() {
        return team2Id;
    }

    public String getTeam2Name() {
        return team2Name;
    }

    public Integer getScheduledOvers() {
        return scheduledOvers;
    }

    public Integer getCurrentOvers() {
        return currentOvers;
    }

    public String getOversRevisionReason() {
        return oversRevisionReason;
    }
    public Long getWinnerTeamId() {
        return winnerTeamId;
    }

    public String getWinnerTeamName() {
        return winnerTeamName;
    }

    public String getResultType() {
        return resultType;
    }

    public String getResultSummary() {
        return resultSummary;
    }

    /** Why the match was abandoned; null for any other match. */
    public String getCancelReason() {
        return cancelReason;
    }

    public void setCancelReason(String cancelReason) {
        this.cancelReason = cancelReason;
    }

    /** True once the finished match has been closed; no ball can be undone after that. */
    public boolean isResultLocked() {
        return resultLocked;
    }

    public void setResultLocked(boolean resultLocked) {
        this.resultLocked = resultLocked;
    }
}
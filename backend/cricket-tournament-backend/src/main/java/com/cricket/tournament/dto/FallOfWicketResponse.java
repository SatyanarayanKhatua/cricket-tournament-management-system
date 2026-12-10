package com.cricket.tournament.dto;

public class FallOfWicketResponse {

    private final int wicket;
    private final int score;
    private final String overs;
    private final Long batterId;
    private final String batterName;
    private final String dismissalType;

    public FallOfWicketResponse(int wicket, int score, String overs,
            Long batterId, String batterName, String dismissalType) {
        this.wicket = wicket;
        this.score = score;
        this.overs = overs;
        this.batterId = batterId;
        this.batterName = batterName;
        this.dismissalType = dismissalType;
    }

    public int getWicket() { return wicket; }
    public int getScore() { return score; }
    public String getOvers() { return overs; }
    public Long getBatterId() { return batterId; }
    public String getBatterName() { return batterName; }
    public String getDismissalType() { return dismissalType; }
}

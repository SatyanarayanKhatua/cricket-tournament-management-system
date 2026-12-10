package com.cricket.tournament.dto;

public class StandingResponse {

    private int position;
    private Long teamId;
    private String teamName;
    private int played;
    private int won;
    private int lost;
    private int tied;
    private int drawn;
    private int noResult;
    private int points;
    private double netRunRate;

    public StandingResponse(int position, Long teamId, String teamName,
            int played, int won, int lost, int tied, int drawn,
            int noResult, int points, double netRunRate) {
        this.position = position;
        this.teamId = teamId;
        this.teamName = teamName;
        this.played = played;
        this.won = won;
        this.lost = lost;
        this.tied = tied;
        this.drawn = drawn;
        this.noResult = noResult;
        this.points = points;
        this.netRunRate = netRunRate;
    }

    public int getPosition() { return position; }
    public Long getTeamId() { return teamId; }
    public String getTeamName() { return teamName; }
    public int getPlayed() { return played; }
    public int getWon() { return won; }
    public int getLost() { return lost; }
    public int getTied() { return tied; }
    public int getDrawn() { return drawn; }
    public int getNoResult() { return noResult; }
    public int getPoints() { return points; }
    public double getNetRunRate() { return netRunRate; }
}

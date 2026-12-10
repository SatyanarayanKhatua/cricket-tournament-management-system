package com.cricket.tournament.dto;

public class PlayerStatsResponse {

    public static class Batting {
        public int innings;
        public int notOuts;
        public int runs;
        public int ballsFaced;
        public int fours;
        public int sixes;
        public int highScore;
        public int fifties;
        public int hundreds;
        public Double average;       // null until the batter has been out
        public double strikeRate;
    }

    public static class Bowling {
        public int innings;
        public int legalBalls;
        public String overs;         // cricket notation, e.g. "3.4"
        public int runsConceded;
        public int wickets;
        public String bestFigures;   // wickets/runs in the best innings
        public Double average;       // null until a wicket is taken
        public double economy;
    }

    public static class Fielding {
        public int catches;
        public int stumpings;
        public int runOuts;
    }

    private Long playerId;
    private String name;
    private String teamName;
    private int matches;
    private final Batting batting = new Batting();
    private final Bowling bowling = new Bowling();
    private final Fielding fielding = new Fielding();

    public Long getPlayerId() { return playerId; }
    public void setPlayerId(Long playerId) { this.playerId = playerId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getTeamName() { return teamName; }
    public void setTeamName(String teamName) { this.teamName = teamName; }
    public int getMatches() { return matches; }
    public void setMatches(int matches) { this.matches = matches; }
    public Batting getBatting() { return batting; }
    public Bowling getBowling() { return bowling; }
    public Fielding getFielding() { return fielding; }
}

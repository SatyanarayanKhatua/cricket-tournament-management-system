package com.cricket.tournament.dto;

import java.util.List;

public class PlayingXiResponse {

    public static class Entry {
        private final Long playerId;
        private final String name;
        private final String role;
        private final boolean playing;
        private final String substituteReason;

        public Entry(Long playerId, String name, String role, boolean playing, String substituteReason) {
            this.playerId = playerId;
            this.name = name;
            this.role = role;
            this.playing = playing;
            this.substituteReason = substituteReason;
        }

        public Long getPlayerId() { return playerId; }
        public String getName() { return name; }
        public String getRole() { return role; }
        public boolean isPlaying() { return playing; }
        public String getSubstituteReason() { return substituteReason; }
    }

    private final boolean defined;
    private final List<Entry> team1;
    private final List<Entry> team2;

    public PlayingXiResponse(boolean defined, List<Entry> team1, List<Entry> team2) {
        this.defined = defined;
        this.team1 = team1;
        this.team2 = team2;
    }

    public boolean isDefined() { return defined; }
    public List<Entry> getTeam1() { return team1; }
    public List<Entry> getTeam2() { return team2; }
}

package com.cricket.tournament.dto;

public class PartnershipResponse {

    private Integer wicket;            // wicket that ended it; null when unbroken or a retirement
    private Long batter1Id;
    private String batter1Name;
    private int batter1Runs;
    private Long batter2Id;
    private String batter2Name;
    private int batter2Runs;
    private int extras;
    private int runs;                  // batters' runs plus extras
    private int balls;                 // legal balls faced together
    private String endedBy;            // dismissal type, null if unbroken

    public Integer getWicket() { return wicket; }
    public void setWicket(Integer wicket) { this.wicket = wicket; }
    public Long getBatter1Id() { return batter1Id; }
    public void setBatter1Id(Long v) { this.batter1Id = v; }
    public String getBatter1Name() { return batter1Name; }
    public void setBatter1Name(String v) { this.batter1Name = v; }
    public int getBatter1Runs() { return batter1Runs; }
    public void setBatter1Runs(int v) { this.batter1Runs = v; }
    public Long getBatter2Id() { return batter2Id; }
    public void setBatter2Id(Long v) { this.batter2Id = v; }
    public String getBatter2Name() { return batter2Name; }
    public void setBatter2Name(String v) { this.batter2Name = v; }
    public int getBatter2Runs() { return batter2Runs; }
    public void setBatter2Runs(int v) { this.batter2Runs = v; }
    public int getExtras() { return extras; }
    public void setExtras(int v) { this.extras = v; }
    public int getRuns() { return runs; }
    public void setRuns(int v) { this.runs = v; }
    public int getBalls() { return balls; }
    public void setBalls(int v) { this.balls = v; }
    public String getEndedBy() { return endedBy; }
    public void setEndedBy(String v) { this.endedBy = v; }
}

package com.cricket.tournament.dto;

import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class RoundRobinRequest {

    @NotNull(message = "Start date is required")
    private LocalDate startDate;

    private LocalTime matchTime = LocalTime.of(10, 0);

    @NotBlank(message = "Venue is required")
    private String venue;

    // Defaults: T20 = 20, ODI = 50; required for CUSTOM; not used for TEST.
    private Integer scheduledOvers;

    @Min(value = 1, message = "At least 1 match per day")
    @Max(value = 6, message = "At most 6 matches per day")
    private int matchesPerDay = 1;

    @Min(value = 1, message = "Slot length must be at least 1 hour")
    @Max(value = 12, message = "Slot length cannot exceed 12 hours")
    private int slotHours = 4;

    // Every pair plays twice (home and away) when true.
    private boolean doubleRoundRobin = false;

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate v) { this.startDate = v; }
    public LocalTime getMatchTime() { return matchTime; }
    public void setMatchTime(LocalTime v) { this.matchTime = v == null ? LocalTime.of(10, 0) : v; }
    public String getVenue() { return venue; }
    public void setVenue(String v) { this.venue = v; }
    public Integer getScheduledOvers() { return scheduledOvers; }
    public void setScheduledOvers(Integer v) { this.scheduledOvers = v; }
    public int getMatchesPerDay() { return matchesPerDay; }
    public void setMatchesPerDay(int v) { this.matchesPerDay = v; }
    public int getSlotHours() { return slotHours; }
    public void setSlotHours(int v) { this.slotHours = v; }
    public boolean isDoubleRoundRobin() { return doubleRoundRobin; }
    public void setDoubleRoundRobin(boolean v) { this.doubleRoundRobin = v; }
}

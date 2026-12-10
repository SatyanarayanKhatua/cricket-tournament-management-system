package com.cricket.tournament.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class TournamentRequest {

    @NotBlank(message = "Tournament name is required")
    private String name;

    @NotBlank(message = "Tournament location is required")
    private String location;

    @NotBlank(message = "Tournament format is required")
    private String format;

    @NotNull(message = "Start date is required")
    @FutureOrPresent(message = "Start date cannot be in the past")
    private LocalDate startDate;

    @NotNull(message = "End date is required")
    private LocalDate endDate;

    @AssertTrue(message = "End date must be on or after start date")
    public boolean isDateRangeValid() {
        if (startDate == null || endDate == null) {
            return true;
        }
        return !endDate.isBefore(startDate);
    }

    private Boolean playoffsEnabled;

    public Boolean getPlayoffsEnabled() { return playoffsEnabled; }
    public void setPlayoffsEnabled(Boolean playoffsEnabled) { this.playoffsEnabled = playoffsEnabled; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public String getFormat() { return format; }
    public void setFormat(String format) { this.format = format; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
}

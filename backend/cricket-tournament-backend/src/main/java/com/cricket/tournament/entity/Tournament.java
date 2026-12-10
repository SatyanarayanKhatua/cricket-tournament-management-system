package com.cricket.tournament.entity;

import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "tournaments")
public class Tournament {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;
	private String name;
	private String location;
	private String format;
	private LocalDate startDate;
	private LocalDate endDate;

    // When true the tournament ends with semi-finals/final after the league.
    @jakarta.persistence.Column(name = "playoffs_enabled", nullable = false,
            columnDefinition = "boolean default false")
    private boolean playoffsEnabled = false;

    public boolean isPlayoffsEnabled() {
        return playoffsEnabled;
    }

    public void setPlayoffsEnabled(boolean playoffsEnabled) {
        this.playoffsEnabled = playoffsEnabled;
    }

    public Tournament() {
    }

    public Tournament(String name, String location, String format,
                      LocalDate startDate, LocalDate endDate) {
        this.name = name;
        this.location = location;
        this.format = format;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    public String getFormat() {
        return format;
    }

    public void setFormat(String format) {
        this.format = format;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }
}

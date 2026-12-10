package com.cricket.tournament.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import com.cricket.tournament.dto.MatchResponse;
import com.cricket.tournament.dto.PlayoffRequest;
import com.cricket.tournament.dto.RoundRobinRequest;
import com.cricket.tournament.service.FixtureService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/tournaments/{tournamentId}")
public class FixtureController {

    private final FixtureService fixtureService;

    public FixtureController(FixtureService fixtureService) {
        this.fixtureService = fixtureService;
    }

    // Generate the whole league schedule (every team plays every other team)
    @PostMapping("/fixtures/round-robin")
    @ResponseStatus(HttpStatus.CREATED)
    public List<MatchResponse> roundRobin(@PathVariable Long tournamentId,
            @Valid @RequestBody RoundRobinRequest request) {
        return fixtureService.generateRoundRobin(tournamentId, request);
    }

    // Create the semi-finals (or a final), then the final from the semi winners
    @PostMapping("/playoffs")
    @ResponseStatus(HttpStatus.CREATED)
    public List<MatchResponse> playoffs(@PathVariable Long tournamentId,
            @Valid @RequestBody PlayoffRequest request) {
        return fixtureService.generatePlayoffs(tournamentId, request);
    }
}

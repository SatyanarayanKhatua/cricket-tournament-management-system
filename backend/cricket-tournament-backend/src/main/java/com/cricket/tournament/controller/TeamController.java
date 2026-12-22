package com.cricket.tournament.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;

import com.cricket.tournament.dto.TeamRequest;
import com.cricket.tournament.dto.TeamResponse;
import com.cricket.tournament.service.TeamService;

@RestController
@RequestMapping("/api")
public class TeamController {

    private final TeamService teamService;

    public TeamController(TeamService teamService) {
        this.teamService = teamService;
    }

    // Create a team under a tournament
    @PostMapping("/tournaments/{tournamentId}/teams")
    @ResponseStatus(HttpStatus.CREATED)
    public TeamResponse createTeam(
            @PathVariable Long tournamentId,
            @Valid @RequestBody TeamRequest request) {

        return teamService.createTeam(tournamentId, request);
    }

    // Get all teams belonging to a tournament
    @GetMapping("/tournaments/{tournamentId}/teams")
    public org.springframework.http.ResponseEntity<List<TeamResponse>> getTeamsByTournament(
            @PathVariable Long tournamentId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {

        return com.cricket.tournament.util.PageUtil.respond(
                teamService.getTeamsByTournament(tournamentId), page, size);
    }

    // Edit a team
    @PutMapping("/teams/{teamId}")
    public TeamResponse updateTeam(
            @PathVariable Long teamId,
            @Valid @RequestBody TeamRequest request) {

        return teamService.updateTeam(teamId, request);
    }

    // Delete a team that has no matches
    @DeleteMapping("/teams/{teamId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTeam(@PathVariable Long teamId) {
        teamService.deleteTeam(teamId);
    }

    // Points table for a tournament
    @GetMapping("/tournaments/{tournamentId}/standings")
    public List<com.cricket.tournament.dto.StandingResponse> getStandings(
            @PathVariable Long tournamentId) {

        return teamService.getStandings(tournamentId);
    }

    // Get a team by its ID
    @GetMapping("/teams/{teamId}")
    public TeamResponse getTeamById(
            @PathVariable Long teamId) {

        return teamService.getTeamById(teamId);
    }
}
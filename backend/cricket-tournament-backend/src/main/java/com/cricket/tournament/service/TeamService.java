package com.cricket.tournament.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cricket.tournament.dto.TeamRequest;
import com.cricket.tournament.dto.StandingResponse;
import com.cricket.tournament.dto.TeamResponse;
import com.cricket.tournament.entity.Team;
import com.cricket.tournament.entity.Tournament;
import com.cricket.tournament.exception.ResourceNotFoundException;
import com.cricket.tournament.repository.TeamRepository;
import com.cricket.tournament.repository.TournamentRepository;

@Service
public class TeamService {

    private final TeamRepository teamRepository;
    private final TournamentRepository tournamentRepository;
    private final com.cricket.tournament.repository.MatchRepository matchRepository;
    private final com.cricket.tournament.repository.PlayerRepository playerRepository;

    public TeamService(
            TeamRepository teamRepository,
            TournamentRepository tournamentRepository,
            com.cricket.tournament.repository.MatchRepository matchRepository,
            com.cricket.tournament.repository.PlayerRepository playerRepository) {

        this.teamRepository = teamRepository;
        this.tournamentRepository = tournamentRepository;
        this.matchRepository = matchRepository;
        this.playerRepository = playerRepository;
    }

    // Create a team under an existing tournament
    @Transactional
    public TeamResponse createTeam(Long tournamentId, TeamRequest request) {

        Tournament tournament = tournamentRepository.findById(tournamentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Tournament not found with ID: " + tournamentId));

        String teamName = request.getName().trim();

        boolean teamExists =
                teamRepository.existsByNameIgnoreCaseAndTournamentId(
                        teamName, tournamentId);

        if (teamExists) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT,
                    "A team with this name already exists in the tournament");
        }

        Team team = new Team();

        team.setName(teamName);
        team.setShortName(request.getShortName().trim().toUpperCase());
        team.setHomeCity(request.getHomeCity().trim());
        team.setTournament(tournament);

        Team savedTeam = teamRepository.save(team);

        return convertToResponse(savedTeam);
    }

    // Retrieve all teams belonging to a tournament
    @Transactional(readOnly = true)
    public List<TeamResponse> getTeamsByTournament(Long tournamentId) {

        if (!tournamentRepository.existsById(tournamentId)) {
            throw new ResourceNotFoundException(
                    "Tournament not found with ID: " + tournamentId);
        }

        return teamRepository.findByTournamentId(tournamentId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // Retrieve one team by ID
    @Transactional(readOnly = true)
    public TeamResponse getTeamById(Long teamId) {

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Team not found with ID: " + teamId));

        return convertToResponse(team);
    }

    // Edit a team's details (name must stay unique within the tournament).
    @Transactional
    public TeamResponse updateTeam(Long teamId, TeamRequest request) {

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Team not found with ID: " + teamId));

        String name = request.getName().trim();

        if (!name.equalsIgnoreCase(team.getName())
                && teamRepository.existsByNameIgnoreCaseAndTournamentId(
                        name, team.getTournament().getId())) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT,
                    "A team with this name already exists in the tournament");
        }

        team.setName(name);
        team.setShortName(request.getShortName().trim().toUpperCase());
        team.setHomeCity(request.getHomeCity().trim());

        return convertToResponse(teamRepository.save(team));
    }

    // Delete a team that has no matches; its players are removed with it.
    @Transactional
    public void deleteTeam(Long teamId) {

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Team not found with ID: " + teamId));

        if (!matchRepository.findByTeam1IdOrTeam2Id(teamId, teamId).isEmpty()) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT,
                    "A team with scheduled or played matches cannot be deleted");
        }

        playerRepository.deleteAll(playerRepository.findByTeamId(teamId));
        teamRepository.delete(team);
    }

    // Points table: points, then wins, then net run rate, then name.
    @Transactional(readOnly = true)
    public List<StandingResponse> getStandings(Long tournamentId) {

        if (!tournamentRepository.existsById(tournamentId)) {
            throw new ResourceNotFoundException(
                    "Tournament not found with ID: " + tournamentId);
        }

        List<Team> teams = new java.util.ArrayList<>(
                teamRepository.findByTournamentId(tournamentId));

        teams.sort(java.util.Comparator
                .comparingInt(Team::getPoints).reversed()
                .thenComparing(java.util.Comparator
                        .comparingInt(Team::getMatchesWon).reversed())
                .thenComparing(java.util.Comparator
                        .comparingDouble(TeamService::netRunRate).reversed())
                .thenComparing(Team::getName, String.CASE_INSENSITIVE_ORDER));

        List<StandingResponse> table = new java.util.ArrayList<>();
        int position = 1;
        for (Team t : teams) {
            table.add(new StandingResponse(position++, t.getId(), t.getName(),
                    t.getMatchesPlayed(), t.getMatchesWon(), t.getMatchesLost(),
                    t.getMatchesTied(), t.getMatchesDrawn(), t.getNoResults(),
                    t.getPoints(), netRunRate(t)));
        }
        return table;
    }

    // Net run rate = runs per over scored - runs per over conceded.
    static double netRunRate(Team t) {
        double scored = t.getBallsFaced() == 0
                ? 0 : t.getRunsScored() * 6.0 / t.getBallsFaced();
        double conceded = t.getBallsBowled() == 0
                ? 0 : t.getRunsConceded() * 6.0 / t.getBallsBowled();
        return Math.round((scored - conceded) * 1000.0) / 1000.0;
    }

    // Convert a Team entity into a TeamResponse DTO
    private TeamResponse convertToResponse(Team team) {

        TeamResponse response = new TeamResponse(
                team.getId(),
                team.getName(),
                team.getShortName(),
                team.getHomeCity(),
                team.getTournament().getId(),
                team.getTournament().getName(),
                team.getMatchesPlayed(),
                team.getMatchesWon()
        );

        response.setStandings(team.getMatchesLost(), team.getMatchesTied(),
                team.getMatchesDrawn(), team.getNoResults(), team.getPoints());
        return response;
    }
}
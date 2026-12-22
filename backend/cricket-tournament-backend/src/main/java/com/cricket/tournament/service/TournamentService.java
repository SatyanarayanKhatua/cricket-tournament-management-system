package com.cricket.tournament.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.cricket.tournament.dto.TournamentRequest;
import com.cricket.tournament.dto.TournamentResponse;
import com.cricket.tournament.entity.Tournament;
import com.cricket.tournament.exception.ResourceNotFoundException;
import com.cricket.tournament.repository.MatchRepository;
import com.cricket.tournament.repository.TeamRepository;
import com.cricket.tournament.repository.TournamentRepository;

@Service
public class TournamentService {

    private final TournamentRepository tournamentRepository;
    private final TeamRepository teamRepository;
    private final MatchRepository matchRepository;
    private final TeamService teamService;

    public TournamentService(
            TournamentRepository tournamentRepository,
            TeamRepository teamRepository,
            MatchRepository matchRepository,
            TeamService teamService) {
        this.teamService = teamService;
        this.tournamentRepository = tournamentRepository;
        this.teamRepository = teamRepository;
        this.matchRepository = matchRepository;
    }

    @Transactional
    public TournamentResponse createTournament(TournamentRequest request) {
        requireNotPast(request.getStartDate());
        Tournament tournament = new Tournament();
        apply(tournament, request);
        return respond(tournamentRepository.save(tournament));
    }

    // Status is derived from the matches: UPCOMING until a match starts,
    // COMPLETED when every match is finished or cancelled (and, with playoffs,
    // the final has been played), otherwise ONGOING. The champion is the final's
    // winner, or the top of the table for a league-only tournament.
    private TournamentResponse respond(Tournament tournament) {
        List<com.cricket.tournament.entity.Match> matches =
                matchRepository.findByTournamentId(tournament.getId());

        java.util.function.Predicate<com.cricket.tournament.entity.Match> finished = m ->
                m.getStatus() == com.cricket.tournament.enums.MatchStatus.COMPLETED
                        || m.getStatus() == com.cricket.tournament.enums.MatchStatus.CANCELLED;

        com.cricket.tournament.entity.Match finalMatch = matches.stream()
                .filter(m -> m.getStage() == com.cricket.tournament.enums.MatchStage.FINAL)
                .findFirst().orElse(null);

        String status;
        if (matches.stream().allMatch(m ->
                m.getStatus() == com.cricket.tournament.enums.MatchStatus.SCHEDULED)) {
            status = "UPCOMING";
        } else if (matches.stream().allMatch(finished)
                && (!tournament.isPlayoffsEnabled() || finalMatch != null)) {
            status = "COMPLETED";
        } else {
            status = "ONGOING";
        }

        TournamentResponse response = new TournamentResponse(tournament).withStatus(status);

        if (status.equals("COMPLETED")) {
            if (tournament.isPlayoffsEnabled()) {
                if (finalMatch != null && finalMatch.getWinner() != null) {
                    response.withChampion(finalMatch.getWinner().getId(),
                            finalMatch.getWinner().getName());
                }
            } else {
                var table = teamService.getStandings(tournament.getId());
                if (!table.isEmpty() && table.get(0).getPlayed() > 0) {
                    response.withChampion(table.get(0).getTeamId(), table.get(0).getTeamName());
                }
            }
        }
        return response;
    }

    @Transactional(readOnly = true)
    public List<TournamentResponse> getAllTournaments() {
        return tournamentRepository.findAll().stream()
                .map(this::respond)
                .toList();
    }

    @Transactional(readOnly = true)
    public TournamentResponse getTournamentById(Long id) {
        return respond(find(id));
    }

    @Transactional
    public TournamentResponse updateTournament(
            Long id, TournamentRequest request) {
        Tournament tournament = find(id);
        // A running tournament keeps its past start date; only a new date is checked.
        if (!request.getStartDate().equals(tournament.getStartDate())) {
            requireNotPast(request.getStartDate());
        }
        apply(tournament, request);
        return respond(tournamentRepository.save(tournament));
    }

    @Transactional
    public void deleteTournament(Long id) {
        Tournament tournament = find(id);

        if (teamRepository.existsByTournamentId(id)
                || matchRepository.existsByTournamentId(id)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot delete a tournament that still has teams or matches");
        }

        tournamentRepository.delete(tournament);
    }

    private void requireNotPast(java.time.LocalDate startDate) {
        if (startDate.isBefore(java.time.LocalDate.now())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Start date cannot be in the past");
        }
    }

    private Tournament find(Long id) {
        return tournamentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Tournament not found with ID: " + id));
    }

    private void apply(Tournament tournament, TournamentRequest request) {
        tournament.setName(request.getName().trim());
        tournament.setLocation(request.getLocation().trim());
        tournament.setFormat(request.getFormat().trim().toUpperCase());
        tournament.setStartDate(request.getStartDate());
        tournament.setEndDate(request.getEndDate());
        if (request.getPlayoffsEnabled() != null) {
            tournament.setPlayoffsEnabled(request.getPlayoffsEnabled());
        }
    }
}

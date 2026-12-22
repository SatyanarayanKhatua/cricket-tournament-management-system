package com.cricket.tournament.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.cricket.tournament.dto.MatchRequest;
import com.cricket.tournament.dto.MatchResponse;
import com.cricket.tournament.dto.PlayoffRequest;
import com.cricket.tournament.dto.RoundRobinRequest;
import com.cricket.tournament.dto.StandingResponse;
import com.cricket.tournament.entity.Match;
import com.cricket.tournament.entity.Team;
import com.cricket.tournament.entity.Tournament;
import com.cricket.tournament.enums.MatchStage;
import com.cricket.tournament.enums.MatchStatus;
import com.cricket.tournament.exception.ResourceNotFoundException;
import com.cricket.tournament.repository.MatchRepository;
import com.cricket.tournament.repository.TeamRepository;
import com.cricket.tournament.repository.TournamentRepository;

/** League fixture generation and the semi-final / final playoffs. */
@Service
public class FixtureService {

    private final TournamentRepository tournamentRepository;
    private final TeamRepository teamRepository;
    private final MatchRepository matchRepository;
    private final MatchService matchService;
    private final TeamService teamService;

    public FixtureService(TournamentRepository tournamentRepository,
            TeamRepository teamRepository, MatchRepository matchRepository,
            MatchService matchService, TeamService teamService) {
        this.tournamentRepository = tournamentRepository;
        this.teamRepository = teamRepository;
        this.matchRepository = matchRepository;
        this.matchService = matchService;
        this.teamService = teamService;
    }

    // ---------- league ----------

    @Transactional
    public List<MatchResponse> generateRoundRobin(Long tournamentId, RoundRobinRequest request) {

        Tournament tournament = findTournament(tournamentId);

        if (matchRepository.existsByTournamentId(tournamentId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This tournament already has matches; fixtures can only be generated once");
        }

        List<Team> teams = new ArrayList<>(teamRepository.findByTournamentId(tournamentId));
        teams.sort(java.util.Comparator.comparing(Team::getId));
        if (teams.size() < 2) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "At least two teams are needed to generate fixtures");
        }

        if (request.getStartDate().isBefore(tournament.getStartDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Fixtures cannot start before the tournament start date");
        }

        Integer overs = request.getScheduledOvers();
        if (overs == null) {
            overs = switch (tournament.getFormat()) {
                case "T20" -> 20;
                case "ODI" -> 50;
                default -> null;
            };
        }

        List<Team[]> pairings = pairings(teams, request.isDoubleRoundRobin());
        List<MatchResponse> created = new ArrayList<>();

        for (int k = 0; k < pairings.size(); k++) {
            Team home = pairings.get(k)[0];
            Team away = pairings.get(k)[1];

            LocalDateTime when = request.getStartDate()
                    .plusDays(k / request.getMatchesPerDay())
                    .atTime(request.getMatchTime())
                    .plusHours((long) (k % request.getMatchesPerDay()) * request.getSlotHours());

            if (when.toLocalDate().isAfter(tournament.getEndDate())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "The fixtures would run past the tournament end date ("
                                + tournament.getEndDate() + "). Use more matches per day "
                                + "or extend the tournament.");
            }

            created.add(createMatch(tournamentId, tournament, home, away,
                    home.getShortName() + " vs " + away.getShortName()
                            + " - Match " + (k + 1),
                    request.getVenue(), when, overs, MatchStage.LEAGUE));
        }
        return created;
    }

    /** Circle method: every team meets every other once (twice if requested). */
    static List<Team[]> pairings(List<Team> teams, boolean twice) {

        List<Team> ring = new ArrayList<>(teams);
        if (ring.size() % 2 == 1) {
            ring.add(null);                               // a bye
        }
        int n = ring.size();
        List<Team[]> firstLeg = new ArrayList<>();

        for (int round = 0; round < n - 1; round++) {
            for (int i = 0; i < n / 2; i++) {
                Team a = ring.get(i);
                Team b = ring.get(n - 1 - i);
                if (a != null && b != null) {
                    // alternate home/away so no team is always "team 1"
                    firstLeg.add(round % 2 == 0 ? new Team[] {a, b} : new Team[] {b, a});
                }
            }
            ring.add(1, ring.remove(n - 1));              // rotate all but the first
        }

        List<Team[]> all = new ArrayList<>(firstLeg);
        if (twice) {
            for (Team[] p : firstLeg) {
                all.add(new Team[] {p[1], p[0]});
            }
        }
        return all;
    }

    // ---------- playoffs ----------

    @Transactional
    public List<MatchResponse> generatePlayoffs(Long tournamentId, PlayoffRequest request) {

        Tournament tournament = findTournament(tournamentId);

        if (!tournament.isPlayoffsEnabled()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Playoffs are not enabled for this tournament");
        }

        List<Match> matches = matchRepository.findByTournamentId(tournamentId);
        List<Match> league = matches.stream()
                .filter(m -> m.getStage() == MatchStage.LEAGUE).toList();
        List<Match> semis = matches.stream()
                .filter(m -> m.getStage() == MatchStage.SEMI_FINAL).toList();
        boolean hasFinal = matches.stream().anyMatch(m -> m.getStage() == MatchStage.FINAL);

        if (hasFinal) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The final has already been scheduled");
        }

        Integer overs = request.getScheduledOvers();
        if (overs == null) {
            overs = switch (tournament.getFormat()) {
                case "T20" -> 20;
                case "ODI" -> 50;
                default -> null;
            };
        }

        List<MatchResponse> created = new ArrayList<>();

        boolean manual = request.getPairings() != null && !request.getPairings().isEmpty();
        if (manual && !semis.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The final is between the semi-final winners; teams cannot be chosen");
        }

        if (semis.isEmpty()) {
            // League must be over before the knockout rounds are drawn.
            if (league.isEmpty() || !league.stream().allMatch(m ->
                    m.getStatus() == MatchStatus.COMPLETED || m.getStatus() == MatchStatus.CANCELLED)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "All league matches must be finished before the playoffs");
            }

            List<StandingResponse> table = teamService.getStandings(tournamentId);

            if (manual) {
                return chosenPlayoffs(tournamentId, tournament, table, request, overs);
            }

            if (table.size() >= 4) {
                created.add(playoff(tournamentId, tournament, table.get(0), table.get(3),
                        "Semi-final 1", request, overs, MatchStage.SEMI_FINAL, 0));
                created.add(playoff(tournamentId, tournament, table.get(1), table.get(2),
                        "Semi-final 2", request, overs, MatchStage.SEMI_FINAL, 4));
            } else if (table.size() >= 2) {
                created.add(playoff(tournamentId, tournament, table.get(0), table.get(1),
                        "Final", request, overs, MatchStage.FINAL, 0));
            } else {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "At least two teams are needed for a final");
            }
            return created;
        }

        // Semi-finals exist: the final is between the two winners.
        if (!semis.stream().allMatch(m -> m.getStatus() == MatchStatus.COMPLETED)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Both semi-finals must be completed before the final");
        }
        if (semis.stream().anyMatch(m -> m.getWinner() == null)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A semi-final has no winner (tie or draw); decide it with a super over "
                            + "or schedule a replacement before the final");
        }

        // Higher semi-final seed (earlier match) is listed first.
        Team a = semis.get(0).getWinner();
        Team b = semis.get(1).getWinner();
        created.add(createMatch(tournamentId, tournament, a, b,
                "Final", request.getVenue(), request.getMatchDateTime(), overs, MatchStage.FINAL));
        return created;
    }

    /** Pairs picked by the admin: two semi-finals, or the final if only 2 or 3 teams. */
    private List<MatchResponse> chosenPlayoffs(Long tournamentId, Tournament tournament,
            List<StandingResponse> table, PlayoffRequest request, Integer overs) {

        int expected = table.size() >= 4 ? 2 : 1;
        if (table.size() < 2 || request.getPairings().size() != expected) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    expected == 2 ? "Choose the teams for both semi-finals"
                            : "Choose the two teams for the final");
        }

        java.util.Map<Long, StandingResponse> byTeam = table.stream().collect(
                java.util.stream.Collectors.toMap(StandingResponse::getTeamId, row -> row));
        java.util.Set<Long> used = new java.util.HashSet<>();
        for (PlayoffRequest.Pairing pair : request.getPairings()) {
            for (Long id : new Long[] {pair.getTeam1Id(), pair.getTeam2Id()}) {
                if (!byTeam.containsKey(id)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Every playoff team must belong to this tournament");
                }
                if (!used.add(id)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "A team can only be chosen once");
                }
            }
        }

        List<MatchResponse> created = new ArrayList<>();
        for (int k = 0; k < expected; k++) {
            PlayoffRequest.Pairing pair = request.getPairings().get(k);
            created.add(playoff(tournamentId, tournament,
                    byTeam.get(pair.getTeam1Id()), byTeam.get(pair.getTeam2Id()),
                    expected == 2 ? "Semi-final " + (k + 1) : "Final", request, overs,
                    expected == 2 ? MatchStage.SEMI_FINAL : MatchStage.FINAL, k * 4));
        }
        return created;
    }

    private MatchResponse playoff(Long tournamentId, Tournament tournament,
            StandingResponse first, StandingResponse second, String name,
            PlayoffRequest request, Integer overs, MatchStage stage, int hoursOffset) {

        Team a = teamRepository.findById(first.getTeamId()).orElseThrow();
        Team b = teamRepository.findById(second.getTeamId()).orElseThrow();
        return createMatch(tournamentId, tournament, a, b, name, request.getVenue(),
                request.getMatchDateTime().plusHours(hoursOffset), overs, stage);
    }

    // ---------- helpers ----------

    private MatchResponse createMatch(Long tournamentId, Tournament tournament,
            Team team1, Team team2, String name, String venue,
            LocalDateTime when, Integer overs, MatchStage stage) {

        MatchRequest mr = new MatchRequest();
        mr.setMatchName(name);
        mr.setFormat(tournament.getFormat());
        mr.setVenue(venue.trim());
        mr.setMatchDateTime(when);
        mr.setTeam1Id(team1.getId());
        mr.setTeam2Id(team2.getId());
        mr.setScheduledOvers(overs);

        MatchResponse response = matchService.createMatch(tournamentId, mr);

        if (stage != MatchStage.LEAGUE) {
            Match match = matchRepository.findById(response.getId()).orElseThrow();
            match.setStage(stage);
            matchRepository.save(match);
            return matchService.getMatchById(match.getId());
        }
        return response;
    }

    private Tournament findTournament(Long id) {
        return tournamentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Tournament not found with ID: " + id));
    }
}

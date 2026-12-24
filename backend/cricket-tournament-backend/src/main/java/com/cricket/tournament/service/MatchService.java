package com.cricket.tournament.service;

import com.cricket.tournament.enums.MatchStatus;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cricket.tournament.dto.MatchRequest;
import com.cricket.tournament.dto.MatchResponse;
import com.cricket.tournament.entity.Match;
import com.cricket.tournament.entity.Team;
import com.cricket.tournament.entity.Tournament;
import com.cricket.tournament.exception.ResourceNotFoundException;
import com.cricket.tournament.repository.MatchRepository;
import com.cricket.tournament.repository.TeamRepository;
import com.cricket.tournament.repository.TournamentRepository;

import com.cricket.tournament.dto.OversRevisionRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@Service
public class MatchService {

    private final MatchRepository matchRepository;
    private final TeamRepository teamRepository;
    private final TournamentRepository tournamentRepository;
    private final MatchResultService matchResultService;
    private final com.cricket.tournament.repository.InningsRepository inningsRepository;
    private final com.cricket.tournament.repository.MatchPlayerRepository matchPlayerRepository;
    private final org.springframework.context.ApplicationEventPublisher events;

    public MatchService(
            MatchRepository matchRepository,
            TeamRepository teamRepository,
            TournamentRepository tournamentRepository,
            MatchResultService matchResultService,
            com.cricket.tournament.repository.InningsRepository inningsRepository,
            com.cricket.tournament.repository.MatchPlayerRepository matchPlayerRepository,
            org.springframework.context.ApplicationEventPublisher events) {

        this.events = events;
        this.matchPlayerRepository = matchPlayerRepository;
        this.inningsRepository = inningsRepository;

        this.matchRepository = matchRepository;
        this.teamRepository = teamRepository;
        this.tournamentRepository = tournamentRepository;
        this.matchResultService = matchResultService;
    }

    // Schedule a match under a tournament
    @Transactional
    public MatchResponse createMatch(Long tournamentId, MatchRequest request) {

        Tournament tournament = tournamentRepository.findById(tournamentId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Tournament not found with ID: " + tournamentId));

        Match match = new Match();
        match.setStatus(MatchStatus.SCHEDULED);
        applyDetails(match, tournament, request);

        applyRules(match, request.getMaxOversPerBowler(),
                request.getConsecutiveOverRestriction(), request.getSuperOverEnabled(),
                request.getCustomRules(), true);

        return convertToResponse(matchRepository.save(match));
    }

    // Edit a match that has not started yet.
    @Transactional
    public MatchResponse updateMatch(Long matchId, MatchRequest request) {

        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Match not found with ID: " + matchId));

        if (match.getStatus() != MatchStatus.SCHEDULED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only a scheduled match can be edited");
        }

        applyDetails(match, match.getTournament(), request);
        applyRules(match, request.getMaxOversPerBowler(),
                request.getConsecutiveOverRestriction(), request.getSuperOverEnabled(),
                request.getCustomRules(), false);

        return convertToResponse(matchRepository.save(match));
    }

    // Delete a match that never started (scheduled, or cancelled before play).
    @Transactional
    public void deleteMatch(Long matchId) {

        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Match not found with ID: " + matchId));

        boolean played = inningsRepository.existsByMatchId(matchId);
        if (played || (match.getStatus() != MatchStatus.SCHEDULED
                && match.getStatus() != MatchStatus.CANCELLED)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A match that has been played is kept for the records and cannot be deleted");
        }

        matchPlayerRepository.deleteByMatchId(matchId);
        matchRepository.delete(match);
    }

    // Validate teams, format and overs, then copy the details onto the match.
    private void applyDetails(Match match, Tournament tournament, MatchRequest request) {

        Long tournamentId = tournament.getId();

        Team team1 = teamRepository.findById(request.getTeam1Id())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Team 1 not found with ID: " + request.getTeam1Id()));

        Team team2 = teamRepository.findById(request.getTeam2Id())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Team 2 not found with ID: " + request.getTeam2Id()));

        // A team cannot play against itself
        if (team1.getId().equals(team2.getId())) {
            throw new IllegalArgumentException(
                    "A team cannot play against itself");
        }

        // Both teams must belong to the selected tournament
        if (!team1.getTournament().getId().equals(tournamentId)
                || !team2.getTournament().getId().equals(tournamentId)) {
            throw new IllegalArgumentException(
                    "Both teams must belong to the selected tournament");
        }

        String format = request.getFormat().trim().toUpperCase();

        // Match format must agree with the tournament format
        if (!tournament.getFormat().trim().equalsIgnoreCase(format)) {
            throw new IllegalArgumentException(
                    "Match format must match the tournament format: "
                            + tournament.getFormat());
        }

        Integer overs = request.getScheduledOvers();

        // Validate overs according to format
        switch (format) {
            case "T20":
                if (overs == null || overs < 1 || overs > 20) {
                    throw new IllegalArgumentException(
                            "T20 matches must have between 1 and 20 scheduled overs");
                }
                break;

            case "ODI":
                if (overs == null || overs < 1 || overs > 50) {
                    throw new IllegalArgumentException(
                            "ODI matches must have between 1 and 50 scheduled overs");
                }
                break;

            case "TEST":
                if (overs != null) {
                    throw new IllegalArgumentException(
                            "Test matches do not use a fixed overs limit");
                }
                break;

            case "CUSTOM":
                if (overs == null || overs < 1) {
                    throw new IllegalArgumentException(
                            "Custom matches require a positive overs limit");
                }
                break;

            default:
                throw new IllegalArgumentException(
                        "Unsupported format. Use T20, ODI, TEST, or CUSTOM");
        }


        match.setMatchName(request.getMatchName().trim());
        match.setFormat(format);
        match.setVenue(request.getVenue().trim());
        match.setMatchDateTime(request.getMatchDateTime());

        match.setTournament(tournament);
        match.setTeam1(team1);
        match.setTeam2(team2);

        // Test length in days (default 5); not applicable to other formats.
        if ("TEST".equals(format)) {
            match.setScheduledDays(request.getScheduledDays() != null
                    ? request.getScheduledDays() : 5);
        } else if (request.getScheduledDays() != null) {
            throw new IllegalArgumentException(
                    "Scheduled days only apply to Test matches");
        }

        match.setScheduledOvers(overs);
        match.setCurrentOvers(overs);

    }

    // Retrieve all matches in a tournament
    @Transactional(readOnly = true)
    public List<MatchResponse> getMatchesByTournament(Long tournamentId) {

        if (!tournamentRepository.existsById(tournamentId)) {
            throw new ResourceNotFoundException(
                    "Tournament not found with ID: " + tournamentId);
        }

        return matchRepository.findByTournamentId(tournamentId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    // Retrieve matches across all tournaments, optionally filtered by status
    @Transactional(readOnly = true)
    public List<MatchResponse> getMatches(MatchStatus status) {

        List<Match> matches = status == null
                ? matchRepository.findAll(
                        org.springframework.data.domain.Sort.by("matchDateTime", "id"))
                : matchRepository.findByStatusOrderByMatchDateTimeAscIdAsc(status);

        return matches.stream()
                .map(this::convertToResponse)
                .toList();
    }

    // Retrieve one match by ID
    @Transactional(readOnly = true)
    public MatchResponse getMatchById(Long matchId) {

        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Match not found with ID: " + matchId));

        return convertToResponse(match);
    }

    // End a Test match as a draw (time ran out).
    @Transactional
    public MatchResponse declareDraw(Long matchId) {
        return convertToResponse(matchResultService.declareDraw(matchId));
    }

    // Test matches: the session has ended (lunch/tea/stumps). After the last
    // session of the last scheduled day the match is drawn if undecided.
    @Transactional
    public MatchResponse endSession(Long matchId) {

        Match match = requireLiveTest(matchId);

        if (match.getCurrentSession() < 3) {
            match.setCurrentSession(match.getCurrentSession() + 1);
        } else {
            advanceDay(match);
        }
        return finishOrSave(match);
    }

    // Test matches: stumps - move straight to the next day.
    @Transactional
    public MatchResponse nextDay(Long matchId) {

        Match match = requireLiveTest(matchId);
        advanceDay(match);
        return finishOrSave(match);
    }

    private void advanceDay(Match match) {
        match.setCurrentDay(match.getCurrentDay() + 1);
        match.setCurrentSession(1);
    }

    private MatchResponse finishOrSave(Match match) {
        if (match.getCurrentDay() > match.getScheduledDays()) {
            // Time has run out with no result: the match is drawn.
            match.setCurrentDay(match.getScheduledDays());
            match.setCurrentSession(3);
            matchRepository.save(match);
            return convertToResponse(matchResultService.declareDraw(match.getId()));
        }
        return convertToResponse(matchRepository.save(match));
    }

    private Match requireLiveTest(Long matchId) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Match not found with ID: " + matchId));
        if (!"TEST".equalsIgnoreCase(match.getFormat())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Days and sessions only apply to Test matches");
        }
        if (match.getStatus() != MatchStatus.LIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The match must be in progress");
        }
        return match;
    }

    // Record a chase target supplied by the umpires (for example from the
    // official Duckworth-Lewis-Stern software). It replaces the scaled target.
    @Transactional
    public MatchResponse setRevisedTarget(Long matchId,
            com.cricket.tournament.dto.RevisedTargetRequest request) {

        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Match not found with ID: " + matchId));

        if ("TEST".equalsIgnoreCase(match.getFormat())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A revised target applies to limited-overs matches only");
        }
        if (match.getStatus() != MatchStatus.LIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The match must be in progress");
        }

        java.util.List<com.cricket.tournament.entity.Innings> list =
                inningsRepository.findByMatchIdOrderByInningsNumberAsc(matchId);
        com.cricket.tournament.entity.Innings first = list.stream()
                .filter(i -> i.getInningsNumber() == 1).findFirst().orElse(null);
        com.cricket.tournament.entity.Innings second = list.stream()
                .filter(i -> i.getInningsNumber() == 2).findFirst().orElse(null);

        if (first == null
                || first.getStatus() != com.cricket.tournament.enums.InningsStatus.COMPLETED
                || (second != null && second.getStatus()
                        == com.cricket.tournament.enums.InningsStatus.COMPLETED)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A revised target can be set after the first innings and before the chase ends");
        }

        if (second != null && request.getTarget() <= second.getTotalRuns()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "The revised target must be above the runs already scored");
        }

        match.setRevisedTarget(request.getTarget());
        MatchResponse saved = convertToResponse(matchRepository.save(match));
        events.publishEvent(new MatchChangedEvent(matchId));
        return saved;
    }

    // Test matches: enforce the follow-on after the first two innings.
    @Transactional
    public MatchResponse enforceFollowOn(Long matchId) {
        return convertToResponse(matchResultService.enforceFollowOn(matchId));
    }

    // Abandon a scheduled or live match with no result.
    @Transactional
    public MatchResponse cancelMatch(Long matchId, String reason, String authorisedBy) {
        return convertToResponse(matchResultService.cancelMatch(matchId, reason, authorisedBy));
    }

    // Convert the database entity into a response DTO

    private MatchResponse convertToResponse(Match match) {

        MatchResponse response = new MatchResponse(
                match.getId(),
                match.getMatchName(),
                match.getFormat(),
                match.getVenue(),
                match.getMatchDateTime(),
                match.getStatus().name(),
                match.getTournament().getId(),
                match.getTournament().getName(),
                match.getTeam1().getId(),
                match.getTeam1().getName(),
                match.getTeam2().getId(),
                match.getTeam2().getName(),
                match.getScheduledOvers(),
                match.getCurrentOvers(),
                match.getOversRevisionReason(),
                match.getWinner() != null
                        ? match.getWinner().getId()
                        : null,
                match.getWinner() != null
                        ? match.getWinner().getName()
                        : null,
                match.getResultType() != null ? match.getResultType().name() : null,
                match.getResultSummary()
        );

        response.setCancelReason(match.getCancelReason());
        response.setResultLocked(match.isResultLocked());
        response.setMaxOversPerBowler(match.getMaxOversPerBowler());
        response.setConsecutiveOverRestriction(
                match.isConsecutiveOverRestriction());
        response.setCustomRules(match.getCustomRules());
        response.setSuperOverEnabled(match.isSuperOverEnabled());
        response.setFollowOnEnforced(match.isFollowOnEnforced());
        boolean test = "TEST".equalsIgnoreCase(match.getFormat());
        response.setSchedule(match.getStage().name(), match.getScheduledDays(),
                test ? match.getCurrentDay() : null,
                test ? match.getCurrentSession() : null,
                match.getRevisedTarget());
        if (match.getTossWinner() != null) {
            response.setToss(match.getTossWinner().getId(),
                    match.getTossWinner().getName(),
                    match.getTossDecision() == null ? null : match.getTossDecision().name());
        }
        if (match.getPlayerOfTheMatch() != null) {
            response.setPlayerOfTheMatch(match.getPlayerOfTheMatch().getId(),
                    match.getPlayerOfTheMatch().getName());
        }
        return response;
    }

    // FR-21: update match rules; allowed only before the match starts
    @Transactional
    public MatchResponse updateRules(Long matchId,
            com.cricket.tournament.dto.MatchRulesRequest request) {

        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Match not found with ID: " + matchId));

        if (match.getStatus() != MatchStatus.SCHEDULED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Match rules are locked once the match has started");
        }

        applyRules(match, request.getMaxOversPerBowler(),
                request.getConsecutiveOverRestriction(), request.getSuperOverEnabled(),
                request.getCustomRules(), false);

        return convertToResponse(matchRepository.save(match));
    }

    private void applyRules(Match match, Integer maxOversPerBowler,
            Boolean consecutiveRestriction, Boolean superOverEnabled,
            String customRules,
            boolean applyDefaults) {

        Integer overs = match.getScheduledOvers();

        if (maxOversPerBowler == null && applyDefaults && overs != null) {
            // Standard limits: T20 = 4, ODI = 10, custom = one fifth of overs
            switch (match.getFormat()) {
                case "T20": maxOversPerBowler = 4; break;
                case "ODI": maxOversPerBowler = 10; break;
                default: maxOversPerBowler = Math.max(1, (int) Math.ceil(overs / 5.0));
            }
            maxOversPerBowler = Math.min(maxOversPerBowler, overs);
        }

        if (maxOversPerBowler != null) {
            if (overs == null) {
                throw new IllegalArgumentException(
                        "Max overs per bowler requires a fixed overs limit");
            }
            if (maxOversPerBowler > overs) {
                throw new IllegalArgumentException(
                        "Max overs per bowler cannot exceed the match overs");
            }
            match.setMaxOversPerBowler(maxOversPerBowler);
        }

        if (consecutiveRestriction != null) {
            match.setConsecutiveOverRestriction(consecutiveRestriction);
        }

        if (superOverEnabled != null) {
            if (superOverEnabled && "TEST".equals(match.getFormat())) {
                throw new IllegalArgumentException(
                        "Super overs are not used in Test matches");
            }
            match.setSuperOverEnabled(superOverEnabled);
        }

        if (customRules != null) {
            match.setCustomRules(customRules.trim());
        }
    }
 

 // Optional: Reduce the overs limit when weather interrupts a match
    @Transactional
    public MatchResponse reviseOvers(
            Long matchId,
            OversRevisionRequest request) {

        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Match not found with ID: " + matchId));

        // Only scheduled or live matches can have their overs revised
        if (match.getStatus() != MatchStatus.SCHEDULED
                && match.getStatus() != MatchStatus.LIVE) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Overs cannot be revised for a completed or cancelled match");
        }

        Integer currentOvers = match.getCurrentOvers();
        Integer revisedOvers = request.getRevisedOvers();

        if (currentOvers == null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This match does not use a fixed overs limit");
        }

        // Overs can only be reduced through this endpoint
        if (revisedOvers >= currentOvers) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Revised overs must be lower than the current overs limit");
        }

        String reason = request.getReason().trim().toUpperCase();

        if (!reason.equals("RAIN")
                && !reason.equals("BAD_LIGHT")
                && !reason.equals("OTHER")) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Reason must be RAIN, BAD_LIGHT, or OTHER");
        }

        // An innings already in progress keeps its own copy of the limit,
        // so it must be updated too, and cannot go below the overs bowled.
        for (com.cricket.tournament.entity.Innings innings :
                inningsRepository.findByMatchIdOrderByInningsNumberAsc(matchId)) {
            if (innings.getStatus()
                    == com.cricket.tournament.enums.InningsStatus.IN_PROGRESS) {
                if (innings.getLegalBalls() >= revisedOvers * 6) {
                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Revised overs must be more than the overs already bowled in the current innings");
                }
                innings.setOversLimit(revisedOvers);
                inningsRepository.save(innings);
            }
        }

        match.setCurrentOvers(revisedOvers);
        match.setOversRevisionReason(reason);

        Match updatedMatch = matchRepository.save(match);

        events.publishEvent(new MatchChangedEvent(matchId));

        return convertToResponse(updatedMatch);
    }
}
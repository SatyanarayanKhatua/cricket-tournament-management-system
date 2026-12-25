package com.cricket.tournament.service;

import com.cricket.tournament.enums.MatchStatus;
import com.cricket.tournament.enums.InningsStatus;
import com.cricket.tournament.util.FreeHit;
import com.cricket.tournament.util.TargetCalculator;

import com.cricket.tournament.dto.InningsRequest;
import com.cricket.tournament.entity.Player;
import com.cricket.tournament.repository.PlayerRepository;
import com.cricket.tournament.dto.InningsResponse;
import com.cricket.tournament.entity.Innings;
import com.cricket.tournament.entity.Match;
import com.cricket.tournament.entity.Team;
import com.cricket.tournament.exception.ResourceNotFoundException;
import com.cricket.tournament.repository.InningsRepository;
import com.cricket.tournament.repository.MatchRepository;
import com.cricket.tournament.repository.TeamRepository;

import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.cricket.tournament.repository.BallDeliveryRepository;
@Service
public class InningsService {

    public static final int MIN_PLAYERS_PER_TEAM = 11;

    private final InningsRepository inningsRepository;
    private final MatchRepository matchRepository;
    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;
    private final BallDeliveryRepository deliveryRepository;
    private final MatchResultService matchResultService;
    private final MatchSetupService matchSetupService;
    private final org.springframework.context.ApplicationEventPublisher events;

    public InningsService(
            InningsRepository inningsRepository,
            MatchRepository matchRepository,
            TeamRepository teamRepository,
            PlayerRepository playerRepository,
            BallDeliveryRepository deliveryRepository,
            MatchResultService matchResultService,
            MatchSetupService matchSetupService,
            org.springframework.context.ApplicationEventPublisher events) {

        this.events = events;
        this.matchSetupService = matchSetupService;
        this.inningsRepository = inningsRepository;
        this.matchRepository = matchRepository;
        this.teamRepository = teamRepository;
        this.playerRepository = playerRepository;
        this.deliveryRepository = deliveryRepository;
        this.matchResultService = matchResultService;
    }

    @Transactional
    public InningsResponse startInnings(
            Long matchId,
            InningsRequest request) {

        Match match = matchRepository.findById(matchId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Match not found with ID: " + matchId));

        // Do not start an innings for a completed or cancelled match.
        if (match.getStatus() == MatchStatus.COMPLETED
                || match.getStatus() == MatchStatus.CANCELLED) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot start an innings for a completed or cancelled match");
        }

        int inningsNumber = request.getInningsNumber();

        if (inningsNumber < 1 || inningsNumber > 4) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Innings number must be between 1 and 4");
        }

        if (!"TEST".equalsIgnoreCase(match.getFormat()) && inningsNumber > 2
                && !match.isSuperOverEnabled()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Limited-overs matches have only two innings");
        }


        


        if (inningsRepository.existsByMatchIdAndInningsNumber(matchId, inningsNumber)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Innings " + inningsNumber + " already exists for this match");
        }

        Team battingTeam = teamRepository.findById(
                request.getBattingTeamId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Batting team not found with ID: "
                                        + request.getBattingTeamId()));

        Team bowlingTeam = teamRepository.findById(
                request.getBowlingTeamId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Bowling team not found with ID: "
                                        + request.getBowlingTeamId()));

        // Both teams must belong to the match's tournament.
        Long tournamentId = match.getTournament().getId();

        if (!tournamentId.equals(battingTeam.getTournament().getId())
                || !tournamentId.equals(
                        bowlingTeam.getTournament().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Both teams must belong to the match's tournament");
        }

        // A team cannot bat against itself.
        if (battingTeam.getId().equals(bowlingTeam.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Batting and bowling teams must be different");
        }
        
     // Load the opening striker.
        Player striker = playerRepository.findById(request.getStrikerId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Striker not found with ID: " + request.getStrikerId()));

        // Load the opening non-striker.
        Player nonStriker = playerRepository.findById(request.getNonStrikerId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Non-striker not found with ID: " + request.getNonStrikerId()));

        // The same player cannot occupy both batting positions.
        if (striker.getId().equals(nonStriker.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Striker and non-striker must be different players");
        }

        // Each side needs a full team of players to play a match.
        for (Team side : new Team[] {battingTeam, bowlingTeam}) {
            if (playerRepository.findByTeamId(side.getId()).size()
                    < MIN_PLAYERS_PER_TEAM) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        side.getName() + " needs at least " + MIN_PLAYERS_PER_TEAM
                                + " players before a match can be played");
            }
        }

        // Both opening batters must belong to the batting team.
        if (!striker.getTeam().getId().equals(battingTeam.getId())
                || !nonStriker.getTeam().getId().equals(battingTeam.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Both opening batters must belong to the batting team");
        }

        // For a two-team match, the innings teams must match the scheduled teams.
        Long team1Id = match.getTeam1().getId();
        Long team2Id = match.getTeam2().getId();

        boolean validPair =
                (battingTeam.getId().equals(team1Id)
                        && bowlingTeam.getId().equals(team2Id))
                || (battingTeam.getId().equals(team2Id)
                        && bowlingTeam.getId().equals(team1Id));

        if (!validPair) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The innings teams must be the two teams scheduled for this match");
        }

        // If the toss was recorded, the first innings must follow its decision.
        if (inningsNumber == 1 && match.getTossWinner() != null
                && match.getTossDecision() != null) {

            Long tossWinnerId = match.getTossWinner().getId();
            Long otherId = tossWinnerId.equals(team1Id) ? team2Id : team1Id;
            Long expectedBat = match.getTossDecision()
                    == com.cricket.tournament.enums.TossDecision.BAT
                    ? tossWinnerId : otherId;

            if (!battingTeam.getId().equals(expectedBat)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "The toss decision means the other team bats first");
            }
        }

        // With a named playing XI, openers must be in it.
        matchSetupService.requireInPlayingXi(matchId, striker);
        matchSetupService.requireInPlayingXi(matchId, nonStriker);

        // Validate the previous innings and the batting/bowling teams.
        if (inningsNumber > 1) {

            Innings previousInnings = inningsRepository
                    .findByMatchIdOrderByInningsNumberAsc(matchId)
                    .stream()
                    .filter(existing ->
                            existing.getInningsNumber() == inningsNumber - 1)
                    .findFirst()
                    .orElseThrow(() ->
                            new ResponseStatusException(
                                    HttpStatus.CONFLICT,
                           
                                   "Start the previous innings before starting innings "
                                            + inningsNumber));

            boolean testMatch = "TEST".equalsIgnoreCase(match.getFormat());

            // A super over is only played after a tied limited-overs match.
            if (!testMatch && inningsNumber > 2) {
                List<Innings> mainInnings = inningsRepository
                        .findByMatchIdOrderByInningsNumberAsc(matchId);
                Innings i1 = mainInnings.stream()
                        .filter(i -> i.getInningsNumber() == 1).findFirst().orElse(null);
                Innings i2 = mainInnings.stream()
                        .filter(i -> i.getInningsNumber() == 2).findFirst().orElse(null);

                if (i1 == null || i2 == null
                        || i1.getStatus() != InningsStatus.COMPLETED
                        || i2.getStatus() != InningsStatus.COMPLETED
                        || i2.getTotalRuns() != TargetCalculator.par(i1, i2)) {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "A super over can only be played after a tied match");
                }
            }

            // Normally the sides swap each innings. Exceptions: the side that
            // chased bats first in a super over, and the follow-on side bats
            // again straight after its first innings.
            boolean sameTeamBatsAgain =
                    (!testMatch && inningsNumber == 3)
                    || (testMatch && inningsNumber == 3
                            && match.isFollowOnEnforced());

            Long expectedBatting = sameTeamBatsAgain
                    ? previousInnings.getBattingTeam().getId()
                    : previousInnings.getBowlingTeam().getId();
            Long expectedBowling = sameTeamBatsAgain
                    ? previousInnings.getBowlingTeam().getId()
                    : previousInnings.getBattingTeam().getId();

            if (!battingTeam.getId().equals(expectedBatting)) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        sameTeamBatsAgain
                                ? "The batting team must be the previous innings' batting team"
                                : "The batting team must be the previous innings' bowling team");
            }

            if (!bowlingTeam.getId().equals(expectedBowling)) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        sameTeamBatsAgain
                                ? "The bowling team must be the previous innings' bowling team"
                                : "The bowling team must be the previous innings' batting team");
            }

            if (previousInnings.getStatus() != InningsStatus.COMPLETED) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "The previous innings must be completed before starting innings "
                                + inningsNumber);
            }
        }



        // Keep this MVP sequential: only one unfinished innings per match.
        boolean unfinishedInningsExists =
                inningsRepository
                        .findByMatchIdOrderByInningsNumberAsc(matchId)
                        .stream()
                        .anyMatch(existing ->
                                InningsStatus.IN_PROGRESS == existing.getStatus());

        if (unfinishedInningsExists) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Complete the current innings before starting another");
        }

        Innings innings = new Innings();

        innings.setMatch(match);
        innings.setInningsNumber(inningsNumber);
        innings.setBattingTeam(battingTeam);
        innings.setBowlingTeam(bowlingTeam);

        innings.setStriker(striker);
        innings.setNonStriker(nonStriker);

        innings.setTotalRuns(0);
        innings.setWickets(0);
        innings.setLegalBalls(0);
        innings.setStatus(InningsStatus.IN_PROGRESS);
        // The opening bowler must be chosen before the first delivery.
        innings.setBowlerSelectionRequired(true);

        // Test matches have no fixed innings overs limit in this MVP.
        if ("TEST".equalsIgnoreCase(match.getFormat())) {
            innings.setOversLimit(null);
        } else if (inningsNumber > 2) {
            // Super over: one over, two wickets.
            innings.setSuperOver(true);
            innings.setOversLimit(1);
        } else {
            Integer oversLimit = match.getCurrentOvers();

            if (oversLimit == null || oversLimit <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "A valid current overs limit is required to start this innings");
            }

            innings.setOversLimit(oversLimit);
        }

        Innings savedInnings = inningsRepository.save(innings);

        // Mark the match as live.
        match.setStatus(MatchStatus.LIVE);
        matchRepository.save(match);

        events.publishEvent(new MatchChangedEvent(match.getId()));

        return convertToResponse(savedInnings);
    }
    
    @Transactional(readOnly = true)
    public java.util.List<InningsResponse> getInningsByMatch(Long matchId) {

        if (!matchRepository.existsById(matchId)) {
            throw new ResourceNotFoundException(
                    "Match not found with ID: " + matchId);
        }

        return inningsRepository
                .findByMatchIdOrderByInningsNumberAsc(matchId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public InningsResponse getInningsById(Long inningsId) {

        Innings innings = inningsRepository.findById(inningsId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Innings not found with ID: " + inningsId));

        return convertToResponse(innings);
    }


    @Transactional
    public InningsResponse assignOpeningBatters(
            Long inningsId,
            InningsRequest request) {

        Innings innings = inningsRepository.findById(inningsId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Innings not found with ID: " + inningsId));

        if (innings.getStatus() != InningsStatus.IN_PROGRESS) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Opening batters can only be assigned to an innings in progress");
        }

        // Do not overwrite batters if deliveries have already been recorded.
        if (deliveryExistsForInnings(inningsId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Opening batters cannot be changed after deliveries have been recorded");
        }

        Player striker = playerRepository.findById(request.getStrikerId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Striker not found with ID: " + request.getStrikerId()));

        Player nonStriker = playerRepository.findById(request.getNonStrikerId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Non-striker not found with ID: " + request.getNonStrikerId()));

        if (striker.getId().equals(nonStriker.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Striker and non-striker must be different players");
        }

        Long battingTeamId = innings.getBattingTeam().getId();

        if (!striker.getTeam().getId().equals(battingTeamId)
                || !nonStriker.getTeam().getId().equals(battingTeamId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Both batters must belong to the innings' batting team");
        }

        matchSetupService.requireInPlayingXi(innings.getMatch().getId(), striker);
        matchSetupService.requireInPlayingXi(innings.getMatch().getId(), nonStriker);

        innings.setStriker(striker);
        innings.setNonStriker(nonStriker);

        return convertToResponse(inningsRepository.save(innings));
    }


    // Declare an innings closed (Test matches only).
    @Transactional
    public InningsResponse declareInnings(Long inningsId) {

        Innings innings = inningsRepository.findById(inningsId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Innings not found with ID: " + inningsId));

        if (!"TEST".equalsIgnoreCase(innings.getMatch().getFormat())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only Test match innings can be declared");
        }

        if (innings.getStatus() != InningsStatus.IN_PROGRESS) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Only an innings in progress can be declared");
        }

        if (innings.getInningsNumber() == 4) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "The fourth innings cannot be declared");
        }

        innings.setDeclared(true);
        innings.setStatus(InningsStatus.COMPLETED);
        innings.setBowlerSelectionRequired(false);
        inningsRepository.save(innings);

        matchResultService.onInningsCompleted(innings);

        events.publishEvent(new MatchChangedEvent(innings.getMatch().getId()));

        return convertToResponse(innings);
    }
    private boolean deliveryExistsForInnings(Long inningsId) {
        return deliveryRepository.existsByInningsIdAndDeliveryNumberGreaterThan(
                inningsId, 0);
    }
 

    
    // Free hit and powerplay phase for limited-overs innings in progress.
    // Fielder positions are not recorded, so the powerplay restriction is
    // reported (phase and how many fielders may be outside the circle) but
    // cannot be enforced.
    private void applyLimitedOversPhase(Innings innings, InningsResponse response) {

        Match match = innings.getMatch();
        if ("TEST".equalsIgnoreCase(match.getFormat())
                || innings.getStatus() != InningsStatus.IN_PROGRESS) {
            return;
        }

        response.setFreeHit(FreeHit.isActive(deliveryRepository
                .findByInningsIdOrderByDeliveryNumberAsc(innings.getId())));

        Integer limit = innings.getOversLimit();
        if (limit == null || innings.isSuperOver()) {
            return;
        }

        int over = innings.getLegalBalls() / 6 + 1;   // over being bowled

        if ("T20".equalsIgnoreCase(match.getFormat()) && limit == 20) {
            response.setPowerplay(over <= 6 ? "POWERPLAY" : "NONE");
            response.setMaxFieldersOutsideCircle(over <= 6 ? 2 : 5);
        } else if ("ODI".equalsIgnoreCase(match.getFormat()) && limit == 50) {
            if (over <= 10) {
                response.setPowerplay("POWERPLAY_1");
                response.setMaxFieldersOutsideCircle(2);
            } else if (over <= 40) {
                response.setPowerplay("POWERPLAY_2");
                response.setMaxFieldersOutsideCircle(4);
            } else {
                response.setPowerplay("POWERPLAY_3");
                response.setMaxFieldersOutsideCircle(5);
            }
        }
    }

    private InningsResponse convertToResponse(Innings innings) {

        InningsResponse response = new InningsResponse();

        // Existing innings details
        response.setId(innings.getId());
        response.setMatchId(innings.getMatch().getId());
        response.setMatchName(innings.getMatch().getMatchName());

        response.setInningsNumber(innings.getInningsNumber());

        response.setBattingTeamId(innings.getBattingTeam().getId());
        response.setBattingTeamName(innings.getBattingTeam().getName());

        response.setBowlingTeamId(innings.getBowlingTeam().getId());
        response.setBowlingTeamName(innings.getBowlingTeam().getName());

        if (innings.getStriker() != null) {
            response.setStrikerId(innings.getStriker().getId());
            response.setStrikerName(innings.getStriker().getName());
        }

        if (innings.getNonStriker() != null) {
            response.setNonStrikerId(innings.getNonStriker().getId());
            response.setNonStrikerName(innings.getNonStriker().getName());
        }

        var bowler = innings.getCurrentBowler();
        response.setBowlerState(bowler == null ? null : bowler.getId(),
                bowler == null ? null : bowler.getName(),
                innings.isBowlerSelectionRequired());

        response.setBatterSelectionRequired(innings.isBatterSelectionRequired());

        response.setTotalRuns(innings.getTotalRuns());
        response.setWickets(innings.getWickets());
        response.setLegalBalls(innings.getLegalBalls());
        response.setOversLimit(innings.getOversLimit());
        response.setStatus(innings.getStatus().name());
        response.setDeclared(innings.isDeclared());
        response.setSuperOver(innings.isSuperOver());
        applyLimitedOversPhase(innings, response);

        // Display completed overs in cricket notation
        int legalBalls = innings.getLegalBalls();

        int completedOvers = legalBalls / 6;
        int ballsInCurrentOver = legalBalls % 6;

        response.setOversCompleted(
                completedOvers + "." + ballsInCurrentOver
        );

        // Calculate chase statistics only for the second innings
        if (innings.getOversLimit() == null
                && innings.getInningsNumber() == 4) {

            // Test match fourth innings: runs needed to overtake the opponent.
            Long teamId = innings.getBattingTeam().getId();
            int own = 0;
            int opponent = 0;

            for (Innings existing : inningsRepository
                    .findByMatchIdOrderByInningsNumberAsc(
                            innings.getMatch().getId())) {
                if (existing.getInningsNumber() == 4) {
                    continue;
                }
                if (existing.getBattingTeam().getId().equals(teamId)) {
                    own += existing.getTotalRuns();
                } else {
                    opponent += existing.getTotalRuns();
                }
            }

            int target = opponent - own + 1;

            response.setTarget(target);
            response.setRunsLeft(Math.max(0, target - innings.getTotalRuns()));
        }

        if (innings.getOversLimit() != null
                && (innings.getInningsNumber() == 2
                        || (innings.isSuperOver()
                                && innings.getInningsNumber() == 4))) {

            Match match = innings.getMatch();

            Innings firstInnings = inningsRepository
                    .findByMatchIdOrderByInningsNumberAsc(match.getId())
                    .stream()
                    .filter(i -> i.getInningsNumber()
                            == innings.getInningsNumber() - 1)
                    .findFirst()
                    .orElse(null);

            if (firstInnings != null) {

                // Scaled if the chasing innings has fewer overs (rain).
                int target = TargetCalculator.target(firstInnings, innings);

                int runsLeft = Math.max(
                        0,
                        target - innings.getTotalRuns()
                );

                int totalBalls = innings.getOversLimit() * 6;

                int ballsRemaining = Math.max(
                        0,
                        totalBalls - innings.getLegalBalls()
                );

                int remainingOvers = ballsRemaining / 6;
                int remainingBalls = ballsRemaining % 6;

                response.setTarget(target);
                response.setRunsLeft(runsLeft);
                response.setBallsRemaining(ballsRemaining);

                response.setOversRemaining(
                        remainingOvers + "." + remainingBalls
                );

                // Required run rate
                if (ballsRemaining > 0 && runsLeft > 0) {

                    double requiredRunRate =
                            (runsLeft * 6.0) / ballsRemaining;

                    response.setRequiredRunRate(
                            Math.round(requiredRunRate * 100.0) / 100.0
                    );

                } else {
                    response.setRequiredRunRate(0.0);
                }
            }
        }

        return response;
    }
}
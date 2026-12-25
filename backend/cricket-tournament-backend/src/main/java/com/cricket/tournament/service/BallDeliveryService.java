package com.cricket.tournament.service;

import com.cricket.tournament.enums.InningsStatus;
import com.cricket.tournament.util.FreeHit;
import com.cricket.tournament.util.TargetCalculator;

import com.cricket.tournament.dto.BallDeliveryRequest;

import com.cricket.tournament.dto.BallDeliveryResponse;
import com.cricket.tournament.entity.BallDelivery;
import com.cricket.tournament.entity.Innings;
import com.cricket.tournament.entity.Player;
import com.cricket.tournament.repository.BallDeliveryRepository;
import com.cricket.tournament.repository.InningsRepository;
import com.cricket.tournament.repository.PlayerRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import com.cricket.tournament.dto.BowlerFiguresResponse;
@Service
public class BallDeliveryService {

    private static final java.util.Set<String> WIDE_DISMISSALS =
            java.util.Set.of("RUN_OUT", "STUMPED", "HIT_WICKET");
    private static final java.util.Set<String> NO_BALL_DISMISSALS =
            java.util.Set.of("RUN_OUT", "OBSTRUCTING_THE_FIELD", "HIT_THE_BALL_TWICE");
    private static final java.util.Set<String> FREE_HIT_DISMISSALS = NO_BALL_DISMISSALS;
    private static final java.util.Set<String> STRIKER_ONLY_DISMISSALS =
            java.util.Set.of("BOWLED", "CAUGHT", "LBW", "STUMPED", "HIT_WICKET", "HIT_THE_BALL_TWICE");

    private final BallDeliveryRepository deliveryRepository;
    private final InningsRepository inningsRepository;
    private final PlayerRepository playerRepository;
    private final MatchResultService matchResultService;
    private final StandingsService standingsService;
    private final MatchSetupService matchSetupService;
    private final org.springframework.context.ApplicationEventPublisher events;

    public BallDeliveryService(
            BallDeliveryRepository deliveryRepository,
            InningsRepository inningsRepository,
            PlayerRepository playerRepository,
            MatchResultService matchResultService,
            StandingsService standingsService,
            MatchSetupService matchSetupService,
            org.springframework.context.ApplicationEventPublisher events) {

        this.events = events;
        this.matchSetupService = matchSetupService;
        this.standingsService = standingsService;

        this.deliveryRepository = deliveryRepository;
        this.inningsRepository = inningsRepository;
        this.playerRepository = playerRepository;
        this.matchResultService = matchResultService;

    }

    @Transactional
    public BallDeliveryResponse recordDelivery(
            Long inningsId,
            BallDeliveryRequest request) {

        // 1. Find the innings.
        Innings innings = inningsRepository.findById(inningsId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Innings not found with ID: " + inningsId));

        // 2. Only an active innings can receive deliveries.
        if (innings.getStatus() != InningsStatus.IN_PROGRESS) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot record a delivery because the innings is not in progress");
        }
        
        if (innings.isBatterSelectionRequired()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Choose the next batter before recording another delivery");
        }

        if (innings.isBowlerSelectionRequired()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Select the next bowler before recording another delivery");
        }

        // 3. Validate scoring inputs before changing anything.
        validateScoringRequest(request);

     // 4. Get the current batters from the innings state.
        Player striker = innings.getStriker();
        Player nonStriker = innings.getNonStriker();

        // The innings must have both batters assigned.
        if (striker == null || nonStriker == null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "The innings must have a striker and non-striker before recording a delivery");
        }

        // 5. Ensure the request matches the current batting state.
        if (!striker.getId().equals(request.getStrikerId())
                || !nonStriker.getId().equals(request.getNonStrikerId())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "The requested batters do not match the current innings state");
        }

     // Load the bowler requested for this delivery.
     Player bowler = findPlayer(request.getBowlerId());

     // Validate that a bowler has been selected for the current over.
     Player currentBowler = innings.getCurrentBowler();

     if (currentBowler == null) {
         throw new ResponseStatusException(
                 HttpStatus.CONFLICT,
                 "No bowler has been selected for the current over");
     }

     // Ensure the requested bowler matches the currently selected bowler.
     if (!currentBowler.getId().equals(bowler.getId())) {
         throw new ResponseStatusException(
                 HttpStatus.CONFLICT,
                 "The requested bowler does not match the currently selected bowler");
     }
     
        // 5. Validate the batting and bowling teams.
        if (striker.getId().equals(nonStriker.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Striker and non-striker must be different players");
        }

        if (!striker.getTeam().getId()
                .equals(innings.getBattingTeam().getId())
                || !nonStriker.getTeam().getId()
                .equals(innings.getBattingTeam().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Both batters must belong to the batting team");
        }

        if (!bowler.getTeam().getId()
                .equals(innings.getBowlingTeam().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Bowler must belong to the bowling team");
        }

        
     // 6. Validate the wicket and dismissed player.
     Player dismissedPlayer = null;
     Player fielder = null;
     Player incomingBatter = null;

     if (request.isWicket()) {

         dismissedPlayer = findPlayer(request.getDismissedPlayerId());

         if (!dismissedPlayer.getId().equals(striker.getId())
                 && !dismissedPlayer.getId().equals(nonStriker.getId())) {

             throw new ResponseStatusException(
                     HttpStatus.BAD_REQUEST,
                     "The dismissed player must be the striker or non-striker");
         }

         if (request.getDismissalType() == null
                 || request.getDismissalType().isBlank()) {

             throw new ResponseStatusException(
                     HttpStatus.BAD_REQUEST,
                     "Dismissal type is required for a wicket");
         }

         String dismissalType = request.getDismissalType()
                 .trim().toUpperCase(Locale.ROOT);

         if (!isSupportedDismissal(dismissalType)) {
             throw new ResponseStatusException(
                     HttpStatus.BAD_REQUEST,
                     "Unsupported dismissal type: " + dismissalType);
         }

         // Free hit: only run out, obstructing the field and hitting the
         // ball twice are possible dismissals.
         if (!"TEST".equalsIgnoreCase(innings.getMatch().getFormat())
                 && FreeHit.isActive(deliveryRepository
                         .findByInningsIdOrderByDeliveryNumberAsc(inningsId))
                 && !FREE_HIT_DISMISSALS.contains(dismissalType)) {

             throw new ResponseStatusException(
                     HttpStatus.BAD_REQUEST,
                     "Free hit: only run out, obstructing the field or hit the ball twice are possible");
         }

         // Bowled, caught, lbw, stumped, hit wicket and hit-the-ball-twice
         // can only dismiss the batter facing the ball.
         if (STRIKER_ONLY_DISMISSALS.contains(dismissalType)
                 && !dismissedPlayer.getId().equals(striker.getId())) {

             throw new ResponseStatusException(
                     HttpStatus.BAD_REQUEST,
                     dismissalType + " can only dismiss the striker");
         }

         if (requiresFielder(dismissalType)
                 && request.getFielderId() == null) {

             throw new ResponseStatusException(
                     HttpStatus.BAD_REQUEST,
                     "A fielder is required for this dismissal type");
         }

         if (request.getFielderId() != null) {

             fielder = findPlayer(request.getFielderId());

             if (!fielder.getTeam().getId()
                     .equals(innings.getBowlingTeam().getId())) {

                 throw new ResponseStatusException(
                         HttpStatus.BAD_REQUEST,
                         "Fielder must belong to the bowling team");
             }
         }

      // Validate the incoming batter if one is provided.
         if (request.getIncomingBatterId() != null) {

             incomingBatter = findPlayer(request.getIncomingBatterId());
             matchSetupService.requireInPlayingXi(
                     innings.getMatch().getId(), incomingBatter);

             // Incoming batter must belong to the batting team.
             if (!incomingBatter.getTeam().getId()
                     .equals(innings.getBattingTeam().getId())) {

                 throw new ResponseStatusException(
                         HttpStatus.BAD_REQUEST,
                         "Incoming batter must belong to the batting team");
             }

             // Incoming batter cannot already be at the crease.
             if (incomingBatter.getId().equals(striker.getId())
                     || incomingBatter.getId().equals(nonStriker.getId())) {

                 throw new ResponseStatusException(
                         HttpStatus.BAD_REQUEST,
                         "Incoming batter is already at the crease");
             }

             // Incoming batter cannot be the player dismissed on this delivery.
             if (incomingBatter.getId().equals(dismissedPlayer.getId())) {

                 throw new ResponseStatusException(
                         HttpStatus.BAD_REQUEST,
                         "Incoming batter cannot be the dismissed player");
             }

          // Check whether the incoming batter was dismissed previously.
             Long incomingBatterId = incomingBatter.getId();

             boolean alreadyDismissed = deliveryRepository
                     .findByInningsIdOrderByDeliveryNumberAsc(inningsId)
                     .stream()
                     .anyMatch(previousDelivery ->
                             previousDelivery.getDismissedPlayer() != null
                                     && previousDelivery.getDismissedPlayer()
                                             .getId()
                                             .equals(incomingBatterId)
                                     && !"RETIRED_HURT".equalsIgnoreCase(
                                             previousDelivery.getDismissalType()));

             if (alreadyDismissed) {
                 throw new ResponseStatusException(
                         HttpStatus.BAD_REQUEST,
                         "A previously dismissed batter cannot return to the crease");
             }
            
         }
         
     if (request.isWicket()
             && "RUN_OUT".equalsIgnoreCase(request.getDismissalType())) {
         runOutSurvivor(striker, nonStriker,
                 request.getBatRuns() + request.getByeRuns()
                         + request.getLegByeRuns()
                         + Math.max(0, request.getWideRuns() - 1),
                 request, dismissedPlayer);
     }

     } else if (request.getDismissedPlayerId() != null
             || request.getDismissalType() != null
             || request.getFielderId() != null
             || request.getIncomingBatterId() != null) {

         throw new ResponseStatusException(
                 HttpStatus.BAD_REQUEST,
                 "Dismissal details cannot be provided when wicket is false");
     }
     	

        // 7. Calculate legal delivery status.
        boolean legalDelivery =
                request.getWideRuns() == 0
                && request.getNoBallRuns() == 0;

        // 8. Calculate runs. The frontend does not supply totalRuns.
        int extras = request.getWideRuns()
                + request.getNoBallRuns()
                + request.getByeRuns()
                + request.getLegByeRuns()
                + request.getPenaltyRuns();

        int totalRuns = request.getBatRuns() + extras;

     // 9. Get the next delivery number from the innings state.
        int deliveryNumber = innings.getNextDeliveryNumber();

        // 10. Create the delivery record.
        BallDelivery delivery = new BallDelivery();

        delivery.setInnings(innings);
        delivery.setDeliveryNumber(deliveryNumber);

        delivery.setStriker(striker);
        delivery.setNonStriker(nonStriker);
        delivery.setBowler(bowler);
        
        delivery.setStrikerBefore(innings.getStriker());
        delivery.setNonStrikerBefore(innings.getNonStriker());
        delivery.setBowlerBefore(innings.getCurrentBowler());
        delivery.setLegalBallsBefore(innings.getLegalBalls());

        delivery.setBatRuns(request.getBatRuns());
        delivery.setWideRuns(request.getWideRuns());
        delivery.setNoBallRuns(request.getNoBallRuns());
        delivery.setByeRuns(request.getByeRuns());
        delivery.setLegByeRuns(request.getLegByeRuns());
        delivery.setPenaltyRuns(request.getPenaltyRuns());

        delivery.setTotalRuns(totalRuns);
        delivery.setLegalDelivery(legalDelivery);

        delivery.setWicket(request.isWicket());
        delivery.setBattersCrossed(request.getBattersCrossed());
        delivery.setRunOutEnd(request.getRunOutEnd());
        delivery.setDismissalType(
                request.isWicket()
                        ? request.getDismissalType()
                                .trim().toUpperCase(Locale.ROOT)
                        : null);
     // Determine whether this dismissal is credited to the bowler.
        boolean bowlerWicket = request.isWicket()
                && countsAsBowlerWicket(request.getDismissalType());

        delivery.setBowlerWicket(bowlerWicket);

        // Calculate the runs charged to the bowler.
        int bowlerRunsConceded = request.getBatRuns()
                + request.getWideRuns()
                + request.getNoBallRuns();

        delivery.setBowlerRunsConceded(bowlerRunsConceded);

        delivery.setDismissedPlayer(dismissedPlayer);
        delivery.setFielder(fielder);
        delivery.setCommentary(request.getCommentary());

        BallDelivery savedDelivery =
                deliveryRepository.save(delivery);
     // Store the bowler currently delivering the ball.
        innings.setCurrentBowler(bowler);
     // Prepare the delivery number for the next ball.
        innings.setNextDeliveryNumber(deliveryNumber + 1);

        // 11. Update the innings totals in the same transaction.
        innings.setTotalRuns(innings.getTotalRuns() + totalRuns);

        if (request.isWicket()
                && countsAsTeamWicket(
                        request.getDismissalType())) {

            innings.setWickets(innings.getWickets() + 1);
        }

        if (legalDelivery) {
            innings.setLegalBalls(innings.getLegalBalls() + 1);
        }
        
     // 11. Calculate completed runs and determine over completion.
        // Runs physically run: bat runs, byes, leg-byes, and the runs run
        // on a wide (everything above the 1 penalty run for the wide itself).
        int completedRuns = request.getBatRuns()
                + request.getByeRuns()
                + request.getLegByeRuns()
                + Math.max(0, request.getWideRuns() - 1);

        boolean overFinished = legalDelivery
                && innings.getLegalBalls() > 0
                && innings.getLegalBalls() % 6 == 0;

        boolean runOut = request.isWicket()
                && "RUN_OUT".equalsIgnoreCase(request.getDismissalType());

        // For normal deliveries, rotate strike for an odd number
        // of completed runs.
        //
        // For run-outs, postpone the final batter-position calculation
        // until the dismissed batter and crossing information are considered.
        if (!runOut && completedRuns % 2 != 0) {
            Player currentStriker = innings.getStriker();

            innings.setStriker(innings.getNonStriker());
            innings.setNonStriker(currentStriker);
        }
     
        // 12. Check whether the innings has reached its limits.
        boolean oversFinished =
                innings.getOversLimit() != null
                && innings.getLegalBalls()
                        >= innings.getOversLimit() * 6;

        boolean wicketsFinished = innings.getWickets() >= innings.maxWickets();

        boolean targetReached = false;

        // Chasing innings: the second innings of a limited-overs match, or
        // the fourth innings of a Test, ends as soon as the target is passed.
        boolean testMatch = "TEST".equalsIgnoreCase(
                innings.getMatch().getFormat());

        if (!testMatch && (innings.getInningsNumber() == 2
                || (innings.isSuperOver() && innings.getInningsNumber() == 4))) {

            // Limited overs: beat the (possibly revised) target of the
            // innings being chased; a super over chases the previous innings.
            int chasedNumber = innings.getInningsNumber() - 1;
            Innings chased = inningsRepository
                    .findByMatchIdOrderByInningsNumberAsc(
                            innings.getMatch().getId())
                    .stream()
                    .filter(i -> i.getInningsNumber() == chasedNumber)
                    .findFirst()
                    .orElse(null);

            targetReached = chased != null
                    && innings.getTotalRuns()
                            >= TargetCalculator.target(chased, innings);

        } else if (testMatch && innings.getInningsNumber() == 4) {

            List<Innings> matchInnings = inningsRepository
                    .findByMatchIdOrderByInningsNumberAsc(
                            innings.getMatch().getId());

            Long chasingTeamId = innings.getBattingTeam().getId();
            int chasingScore = 0;
            int opponentScore = 0;

            for (Innings existing : matchInnings) {
                if (existing.getBattingTeam().getId().equals(chasingTeamId)) {
                    chasingScore += existing.getTotalRuns();
                } else {
                    opponentScore += existing.getTotalRuns();
                }
            }

            // The current innings is already included in chasingScore.
            targetReached = chasingScore > opponentScore;
        }

     // Determine whether the innings has ended.
        boolean inningsCompleted =
                targetReached || oversFinished || wicketsFinished;

        // With no incoming batter named, the dismissed batter's end stays empty
        // and the scorer picks the next batter in a second step.
        boolean batterPending = request.isWicket()
                && !inningsCompleted
                && incomingBatter == null;
        if (batterPending) {
            innings.setBatterSelectionRequired(true);
        }

        // Mark the innings as completed when any limit is reached.
        if (inningsCompleted) {
            innings.setStatus(InningsStatus.COMPLETED);
        }
        if (overFinished && !inningsCompleted) {
            innings.setBowlerSelectionRequired(true);
        }
     // Replace the dismissed batter and handle end-of-over rotation.
        if (request.isWicket() && !inningsCompleted) {

            boolean dismissedWasStriker =
                    dismissedPlayer.getId().equals(striker.getId());

            if (runOut) {

                // The incoming batter takes the end where the run-out
                // happened and the surviving batter takes the other end.
                // Whoever is at the striker's end faces the next ball.
                Player survivor = runOutSurvivor(striker, nonStriker,
                        completedRuns, request, dismissedPlayer);

                if ("STRIKER_END".equalsIgnoreCase(request.getRunOutEnd())) {
                    innings.setStriker(incomingBatter);
                    innings.setNonStriker(survivor);
                } else {
                    innings.setStriker(survivor);
                    innings.setNonStriker(incomingBatter);
                }

            } else {

                /*
                 * For other dismissals, the incoming batter replaces
                 * the dismissed batter at the appropriate end.
                 *
                 * The normal completed-run rotation has already
                 * been applied above.
                 */
                if (dismissedWasStriker) {
                    innings.setStriker(incomingBatter);
                } else {
                    innings.setNonStriker(incomingBatter);
                }
            }

         
        }
        // Rotate strike at the end of every completed over,
        // regardless of whether a wicket occurred.
        if (overFinished && !inningsCompleted) {
        	Player currentStriker = innings.getStriker();

        	innings.setStriker(innings.getNonStriker());
        	innings.setNonStriker(currentStriker);
        }

        inningsRepository.save(innings);

        // Work out the match result whenever an innings finishes.
        if (innings.getStatus() == InningsStatus.COMPLETED) {
            matchResultService.onInningsCompleted(innings);
        }

        BallDeliveryResponse response = convertToResponse(savedDelivery);

        response.setOverFinished(overFinished);

        response.setBowlerSelectionRequired(
                overFinished && !inningsCompleted
        );

        events.publishEvent(new MatchChangedEvent(innings.getMatch().getId()));

        return response;
        
    	}

    /**
     * A batter leaves the crease between balls: retired hurt (may return
     * later, not a wicket) or retired out (counts as a wicket).
     */
    @Transactional
    public BallDeliveryResponse retireBatter(Long inningsId,
            com.cricket.tournament.dto.RetireRequest request) {

        Innings innings = inningsRepository.findById(inningsId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Innings not found with ID: " + inningsId));

        if (innings.getStatus() != InningsStatus.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A batter can only retire during an innings in progress");
        }
        if (innings.isBatterSelectionRequired()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Choose the next batter before recording a retirement");
        }
        if (innings.getCurrentBowler() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Select the bowler before recording a retirement");
        }

        String type = request.getType().trim().toUpperCase(Locale.ROOT);
        if (!type.equals("RETIRED_HURT") && !type.equals("RETIRED_OUT")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Type must be RETIRED_HURT or RETIRED_OUT");
        }

        Player striker = innings.getStriker();
        Player nonStriker = innings.getNonStriker();
        Player batter = findPlayer(request.getBatterId());

        boolean wasStriker = batter.getId().equals(striker.getId());
        if (!wasStriker && !batter.getId().equals(nonStriker.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Only a batter at the crease can retire");
        }

        boolean teamWicket = type.equals("RETIRED_OUT");
        boolean innsEnds = teamWicket
                && innings.getWickets() + 1 >= innings.maxWickets();

        Player incoming = null;
        if (!innsEnds) {
            if (request.getIncomingBatterId() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Incoming batter ID is required because the innings continues");
            }
            incoming = findPlayer(request.getIncomingBatterId());
            matchSetupService.requireInPlayingXi(
                    innings.getMatch().getId(), incoming);
            if (!incoming.getTeam().getId().equals(innings.getBattingTeam().getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Incoming batter must belong to the batting team");
            }
            if (incoming.getId().equals(striker.getId())
                    || incoming.getId().equals(nonStriker.getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Incoming batter is already at the crease");
            }
            Long incomingId = incoming.getId();
            boolean dismissedBefore = deliveryRepository
                    .findByInningsIdOrderByDeliveryNumberAsc(inningsId).stream()
                    .anyMatch(d -> d.getDismissedPlayer() != null
                            && d.getDismissedPlayer().getId().equals(incomingId)
                            && !"RETIRED_HURT".equalsIgnoreCase(d.getDismissalType()));
            if (dismissedBefore) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "A previously dismissed batter cannot return to the crease");
            }
        }

        BallDelivery event = new BallDelivery();
        event.setInnings(innings);
        event.setDeliveryNumber(innings.getNextDeliveryNumber());
        event.setStriker(striker);
        event.setNonStriker(nonStriker);
        event.setBowler(innings.getCurrentBowler());
        event.setStrikerBefore(striker);
        event.setNonStrikerBefore(nonStriker);
        event.setBowlerBefore(innings.getCurrentBowler());
        event.setLegalBallsBefore(innings.getLegalBalls());
        event.setLegalDelivery(false);
        event.setDead(true);
        event.setWicket(true);
        event.setDismissalType(type);
        event.setDismissedPlayer(batter);
        event.setBowlerWicket(false);
        event.setCommentary(request.getCommentary());
        BallDelivery saved = deliveryRepository.save(event);

        innings.setNextDeliveryNumber(innings.getNextDeliveryNumber() + 1);

        if (teamWicket) {
            innings.setWickets(innings.getWickets() + 1);
        }

        if (innsEnds) {
            innings.setStatus(InningsStatus.COMPLETED);
        } else if (wasStriker) {
            innings.setStriker(incoming);
        } else {
            innings.setNonStriker(incoming);
        }

        inningsRepository.save(innings);

        if (innings.getStatus() == InningsStatus.COMPLETED) {
            matchResultService.onInningsCompleted(innings);
        }

        events.publishEvent(new MatchChangedEvent(innings.getMatch().getId()));

        return convertToResponse(saved);
    }

    /**
     * Removes the most recent delivery (or retirement) of the latest innings,
     * restoring batters, bowler, totals and wickets. If that ball had ended
     * the innings or the match, both are reopened and the standings rebuilt.
     * To correct a wrongly entered ball: undo it, then enter it again.
     */
    @Transactional
    public BallDeliveryResponse undoLastDelivery(Long inningsId) {

        Innings innings = inningsRepository.findById(inningsId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Innings not found with ID: " + inningsId));

        var match = innings.getMatch();

        boolean latest = inningsRepository
                .findByMatchIdOrderByInningsNumberAsc(match.getId()).stream()
                .noneMatch(i -> i.getInningsNumber() > innings.getInningsNumber());
        if (!latest) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Only the latest innings can be corrected");
        }
        if (innings.isDeclared()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A declared innings cannot be corrected");
        }
        if (match.getStatus() == com.cricket.tournament.enums.MatchStatus.CANCELLED
                || match.getResultType() == com.cricket.tournament.enums.ResultType.DRAW) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A cancelled or drawn match cannot be corrected");
        }

        // Closing the match (or saving its player of the match) locks the result for good.
        if (match.isResultLocked()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The match has been closed, so the last ball can no longer be undone");
        }

        BallDelivery last = deliveryRepository
                .findTopByInningsIdOrderByDeliveryNumberDesc(inningsId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                        "There are no deliveries to undo in this innings"));

        BallDeliveryResponse removed = convertToResponse(last);

        boolean reopenMatch = match.getStatus()
                == com.cricket.tournament.enums.MatchStatus.COMPLETED;
        if (reopenMatch) {
            match.setStatus(com.cricket.tournament.enums.MatchStatus.LIVE);
            match.setWinner(null);
            match.setResultType(null);
            match.setResultSummary(null);
        }

        innings.setStriker(last.getStrikerBefore());
        innings.setNonStriker(last.getNonStrikerBefore());
        innings.setCurrentBowler(last.getBowlerBefore());
        innings.setLegalBalls(last.getLegalBallsBefore());
        innings.setTotalRuns(innings.getTotalRuns() - last.getTotalRuns());
        if (last.isWicket() && countsAsTeamWicket(last.getDismissalType())) {
            innings.setWickets(innings.getWickets() - 1);
        }
        innings.setNextDeliveryNumber(last.getDeliveryNumber());
        innings.setBowlerSelectionRequired(false);
        innings.setBatterSelectionRequired(false);
        innings.setStatus(InningsStatus.IN_PROGRESS);

        deliveryRepository.delete(last);
        inningsRepository.save(innings);

        if (reopenMatch) {
            standingsService.recalculate(match.getTournament().getId());
        }

        events.publishEvent(new MatchChangedEvent(match.getId()));

        return removed;
    }

    private Player findPlayer(Long playerId) {
        if (playerId == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Player ID is required");
        }

        return playerRepository.findById(playerId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Player not found with ID: " + playerId));
    }

    private void validateScoringRequest(BallDeliveryRequest request) {

        if (request.getBatRuns() < 0 || request.getBatRuns() > 6
                || request.getWideRuns() < 0
                || request.getNoBallRuns() < 0
                || request.getByeRuns() < 0
                || request.getLegByeRuns() < 0
                || request.getPenaltyRuns() < 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Run values must be non-negative, and bat runs must be between 0 and 6");
        }

        boolean wide = request.getWideRuns() > 0;
        boolean noBall = request.getNoBallRuns() > 0;
        boolean bye = request.getByeRuns() > 0;
        boolean legBye = request.getLegByeRuns() > 0;

        if (wide && (noBall || bye || legBye || request.getBatRuns() > 0)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Wide runs cannot be combined with bat runs, no-ball runs, byes, or leg-byes");
        }

        if (bye && legBye) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Byes and leg-byes cannot both be recorded on the same delivery");
        }

        if ((bye || legBye) && request.getBatRuns() > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Byes and leg-byes cannot be combined with bat runs");
        }

        // Penalty runs are awarded in multiples of five.
        if (request.getPenaltyRuns() % 5 != 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Penalty runs must be a multiple of 5");
        }
        if (request.getDismissalType() != null
                && !request.isWicket()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Dismissal type requires wicket=true");
        }

        if (request.isWicket()
                && request.getDismissedPlayerId() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Dismissed player ID is required for a wicket");
        }

        // Which dismissals are possible on a wide or a no-ball.
        if (request.isWicket() && request.getDismissalType() != null
                && (wide || noBall)) {

            String type = request.getDismissalType().trim().toUpperCase(Locale.ROOT);

            if (wide && !WIDE_DISMISSALS.contains(type)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "On a wide only run out, stumped or hit wicket are possible");
            }
            if (noBall && !NO_BALL_DISMISSALS.contains(type)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "On a no-ball only run out, obstructing the field or hit the ball twice are possible");
            }
        }
        // Runs are not scored on a ball that ends with a non-run-out dismissal
        // (the ball is dead), so completed runs cannot be recorded with it.
        if (request.isWicket()
                && request.getDismissalType() != null
                && !"RUN_OUT".equalsIgnoreCase(request.getDismissalType())
                && (request.getBatRuns() > 0 || request.getByeRuns() > 0
                        || request.getLegByeRuns() > 0)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Bat runs, byes and leg-byes cannot be recorded with a dismissal other than run out");
        }
     // Validate the run-out end.
        String runOutEnd = request.getRunOutEnd();

        if (request.isWicket()
                && "RUN_OUT".equalsIgnoreCase(request.getDismissalType())) {

            if (runOutEnd == null || runOutEnd.isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Run-out end is required for a run-out dismissal");
            }

            if (!"STRIKER_END".equalsIgnoreCase(runOutEnd)
                    && !"NON_STRIKER_END".equalsIgnoreCase(runOutEnd)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Run-out end must be STRIKER_END or NON_STRIKER_END");
            }

        } else if (runOutEnd != null && !runOutEnd.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Run-out end can only be provided for a run-out dismissal");
        }
    }

    /**
     * Works out which batter survives a run-out and checks that the dismissed
     * batter is consistent with the run-out end and crossing information.
     *
     * After the completed runs, one batter is at the striker's end and the
     * other at the bowler's end. On an unfinished run they head to opposite
     * ends. If they have crossed, the batter at the striker's end is heading
     * to the bowler's end (and vice versa); if not, each is still at/returning
     * to their own end.
     */
    private Player runOutSurvivor(Player striker, Player nonStriker,
            int completedRuns, BallDeliveryRequest request,
            Player dismissed) {

        boolean swapped = completedRuns % 2 != 0;
        Player atStrikerEnd = swapped ? nonStriker : striker;
        Player atBowlerEnd = swapped ? striker : nonStriker;

        boolean strikerEnd =
                "STRIKER_END".equalsIgnoreCase(request.getRunOutEnd());
        boolean crossed = Boolean.TRUE.equals(request.getBattersCrossed());

        Player expected = strikerEnd
                ? (crossed ? atBowlerEnd : atStrikerEnd)
                : (crossed ? atStrikerEnd : atBowlerEnd);

        if (!expected.getId().equals(dismissed.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Dismissed batter does not match the run-out end and crossing information");
        }

        return dismissed.getId().equals(striker.getId()) ? nonStriker : striker;
    }

    private boolean isSupportedDismissal(String type) {
        if (type == null || type.isBlank()) {
            return false;
        }

        return switch (type.trim().toUpperCase(Locale.ROOT)) {
            case "BOWLED",
                 "CAUGHT",
                 "LBW",
                 "RUN_OUT",
                 "STUMPED",
                 "HIT_WICKET",
                 "OBSTRUCTING_THE_FIELD",
                 "HIT_THE_BALL_TWICE",
                 "TIMED_OUT",
                 "RETIRED_OUT",
                 "RETIRED_HURT" -> true;

            default -> false;
        };
    }

    private boolean requiresFielder(String type) {
        return switch (type) {
            case "CAUGHT",
                 "RUN_OUT",
                 "STUMPED",
                 "OBSTRUCTING_THE_FIELD" -> true;

            default -> false;
        };
    }

    private boolean countsAsTeamWicket(String type) {
        if (type == null) {
            return false;
        }

        return switch (type.trim().toUpperCase(Locale.ROOT)) {
            case "BOWLED",
                 "CAUGHT",
                 "LBW",
                 "RUN_OUT",
                 "STUMPED",
                 "HIT_WICKET",
                 "OBSTRUCTING_THE_FIELD",
                 "HIT_THE_BALL_TWICE",
                 "TIMED_OUT",
                 "RETIRED_OUT" -> true;

            case "RETIRED_HURT" -> false;

            default -> false;
        };
    }

    private BallDeliveryResponse convertToResponse(
            BallDelivery delivery) {

        BallDeliveryResponse response = new BallDeliveryResponse();

        response.setId(delivery.getId());
        response.setInningsId(delivery.getInnings().getId());
        response.setDeliveryNumber(delivery.getDeliveryNumber());

        response.setStrikerId(delivery.getStriker().getId());
        response.setStrikerName(delivery.getStriker().getName());

        response.setNonStrikerId(delivery.getNonStriker().getId());
        response.setNonStrikerName(delivery.getNonStriker().getName());

        response.setBowlerId(delivery.getBowler().getId());
        response.setBowlerName(delivery.getBowler().getName());

        response.setBatRuns(delivery.getBatRuns());
        response.setWideRuns(delivery.getWideRuns());
        response.setNoBallRuns(delivery.getNoBallRuns());
        response.setByeRuns(delivery.getByeRuns());
        response.setLegByeRuns(delivery.getLegByeRuns());
        response.setPenaltyRuns(delivery.getPenaltyRuns());

        int totalExtras = delivery.getWideRuns()
                + delivery.getNoBallRuns()
                + delivery.getByeRuns()
                + delivery.getLegByeRuns()
                + delivery.getPenaltyRuns();

        response.setTotalExtras(totalExtras);
        response.setTotalRuns(delivery.getTotalRuns());
        
     // Map delivery legality from the saved entity.
        response.setLegalDelivery(delivery.isLegalDelivery());

        response.setWicket(delivery.isWicket());
        response.setBattersCrossed(delivery.getBattersCrossed());
        response.setRunOutEnd(delivery.getRunOutEnd());
        response.setDismissalType(delivery.getDismissalType());

        if (delivery.getDismissedPlayer() != null) {
            response.setDismissedPlayerId(
                    delivery.getDismissedPlayer().getId());
            response.setDismissedPlayerName(
                    delivery.getDismissedPlayer().getName());
        }

        if (delivery.getFielder() != null) {
            response.setFielderId(delivery.getFielder().getId());
            response.setFielderName(delivery.getFielder().getName());
        }

        response.setCommentary(delivery.getCommentary());

        return response;
    }
    
    @Transactional(readOnly = true)
    public BowlerFiguresResponse getBowlerFigures(
            Long inningsId,
            Long bowlerId) {

        // Verify that the innings exists.
        if (!inningsRepository.existsById(inningsId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Innings not found with ID: " + inningsId);
        }

        // Verify that the bowler exists.
        Player bowler = findPlayer(bowlerId);

        // Retrieve all recorded deliveries for the innings.
        var deliveries =
                deliveryRepository
                        .findByInningsIdOrderByDeliveryNumberAsc(inningsId);

        int legalBalls = 0;
        int runsConceded = 0;
        int wickets = 0;

        for (BallDelivery delivery : deliveries) {

            // Count only deliveries bowled by the requested bowler.
            if (!delivery.getBowler().getId().equals(bowlerId)) {
                continue;
            }

            // Wides and no-balls do not count as legal balls.
            if (delivery.isLegalDelivery()) {
                legalBalls++;
            }

            // Byes and leg-byes are not charged to the bowler.
            runsConceded += delivery.getBatRuns()
                    + delivery.getWideRuns()
                    + delivery.getNoBallRuns();

            // Count only wickets credited to the bowler.
            if (delivery.isBowlerWicket()) {
                wickets++;
            }
        }

        // Calculate economy without dividing by zero.
        double economy = legalBalls == 0
                ? 0.0
                : (runsConceded * 6.0) / legalBalls;

        BowlerFiguresResponse response = new BowlerFiguresResponse();

        response.setBowlerId(bowler.getId());
        response.setBowlerName(bowler.getName());
        response.setLegalBalls(legalBalls);
        response.setRunsConceded(runsConceded);
        response.setWickets(wickets);
        response.setEconomy(Math.round(economy * 100.0) / 100.0);

        return response;
    }
    private boolean countsAsBowlerWicket(String dismissalType) {
        if (dismissalType == null || dismissalType.isBlank()) {
            return false;
        }

        return switch (dismissalType.trim().toUpperCase(Locale.ROOT)) {
            case "BOWLED",
                 "CAUGHT",
                 "LBW",
                 "STUMPED",
                 "HIT_WICKET" -> true;

            case "RUN_OUT",
                 "OBSTRUCTING_THE_FIELD",
                 "HIT_THE_BALL_TWICE",
                 "TIMED_OUT",
                 "RETIRED_OUT",
                 "RETIRED_HURT" -> false;

            default -> false;
        };
    }
   
    @Transactional(readOnly = true)
    public java.util.List<BallDeliveryResponse> getDeliveries(Long inningsId) {

        if (!inningsRepository.existsById(inningsId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Innings not found with ID: " + inningsId
            );
        }

        return deliveryRepository
                .findByInningsIdOrderByDeliveryNumberAsc(inningsId)
                .stream()
                .map(this::convertToResponse)
                .toList();
    }
    

}
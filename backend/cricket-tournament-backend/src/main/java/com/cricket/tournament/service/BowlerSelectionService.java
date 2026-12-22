package com.cricket.tournament.service;

import com.cricket.tournament.enums.InningsStatus;

import com.cricket.tournament.dto.EligibleBowlerResponse;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class BowlerSelectionService {

    private final InningsRepository inningsRepository;
    private final PlayerRepository playerRepository;
    private final BallDeliveryRepository deliveryRepository;
    private final MatchSetupService matchSetupService;
    private final org.springframework.context.ApplicationEventPublisher events;

    public BowlerSelectionService(
            InningsRepository inningsRepository,
            PlayerRepository playerRepository,
            BallDeliveryRepository deliveryRepository,
            MatchSetupService matchSetupService,
            org.springframework.context.ApplicationEventPublisher events) {

        this.events = events;

        this.matchSetupService = matchSetupService;
        this.inningsRepository = inningsRepository;
        this.playerRepository = playerRepository;
        this.deliveryRepository = deliveryRepository;
    }

    @Transactional(readOnly = true)
    public List<EligibleBowlerResponse> getEligibleBowlers(Long inningsId) {

        Innings innings = findInnings(inningsId);

        if (innings.getStatus() != InningsStatus.IN_PROGRESS) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Bowler selection is available only during an active innings");
        }

        if (!innings.isBowlerSelectionRequired()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A new bowler is not required at this time");
        }

        return candidates(innings, null);
    }

    /** Who could finish the current over in place of the present bowler. */
    @Transactional(readOnly = true)
    public List<EligibleBowlerResponse> getReplacementBowlers(Long inningsId) {

        Innings innings = findInnings(inningsId);
        requireReplaceable(innings);

        return candidates(innings, innings.getCurrentBowler().getId());
    }

    /**
     * Another bowler takes over, for example after an injury. The part over
     * counts towards both bowlers' limits, and with the consecutive-over
     * restriction neither of them may bowl the next one.
     */
    @Transactional
    public void replaceBowler(Long inningsId, Long bowlerId) {

        Innings innings = findInnings(inningsId);
        requireReplaceable(innings);

        if (innings.getCurrentBowler().getId().equals(bowlerId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "This player is already bowling");
        }

        Player bowler = validateBowler(innings, bowlerId);

        innings.setCurrentBowler(bowler);
        inningsRepository.save(innings);
        events.publishEvent(new MatchChangedEvent(innings.getMatch().getId()));
    }

    private void requireReplaceable(Innings innings) {
        if (innings.getStatus() != InningsStatus.IN_PROGRESS
                || innings.isBowlerSelectionRequired()
                || innings.getCurrentBowler() == null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A bowler can only be replaced while an over is being bowled");
        }
    }

    private List<EligibleBowlerResponse> candidates(Innings innings, Long excludedId) {

        java.util.Set<Long> previous = previousOverBowlers(innings);
        Map<Long, Integer> oversByBowler = oversByBowler(innings);
        java.util.Set<Long> xi = matchSetupService
                .playingIds(innings.getMatch().getId());

        return playerRepository
                .findByTeamId(innings.getBowlingTeam().getId())
                .stream()
                .filter(Player::bowls)
                .filter(player -> !player.getId().equals(excludedId))
                .filter(player -> !previous.contains(player.getId()))
                .filter(player -> !hasReachedQuota(
                        innings, oversByBowler, player.getId()))
                .filter(player -> xi.isEmpty() || xi.contains(player.getId()))
                .map(player -> new EligibleBowlerResponse(
                        player.getId(),
                        player.getName(),
                        player.getRole(),
                        player.getBowlingStyle()))
                .toList();
    }

    /** Checks shared by choosing a bowler for an over and replacing one during it. */
    private Player validateBowler(Innings innings, Long bowlerId) {

        Player bowler = playerRepository.findById(bowlerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Player not found with ID: " + bowlerId));

        if (!Objects.equals(
                bowler.getTeam().getId(),
                innings.getBowlingTeam().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Selected bowler must belong to the bowling team");
        }

        if (!bowler.bowls()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "This player is not marked as able to bowl");
        }

        matchSetupService.requireInPlayingXi(innings.getMatch().getId(), bowler);

        if (hasReachedQuota(innings, oversByBowler(innings), bowlerId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This bowler has already bowled the maximum "
                            + innings.getMatch().getMaxOversPerBowler()
                            + " overs allowed for this match");
        }

        if (previousOverBowlers(innings).contains(bowlerId)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The bowler who bowled the previous over cannot bowl this over");
        }

        return bowler;
    }

    @Transactional
    public void selectBowler(Long inningsId, Long bowlerId) {

        if (bowlerId == null || bowlerId <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A valid bowler ID is required");
        }

        Innings innings = inningsRepository.findById(inningsId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Innings not found with ID: " + inningsId));

        if (innings.getStatus() != InningsStatus.IN_PROGRESS) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot select a bowler because the innings is not in progress");
        }

        if (!innings.isBowlerSelectionRequired()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A new bowler is not required at this time");
        }

        Player bowler = validateBowler(innings, bowlerId);

        innings.setCurrentBowler(bowler);
        innings.setBowlerSelectionRequired(false);

        inningsRepository.save(innings);
    }

    private Innings findInnings(Long inningsId) {

        return inningsRepository.findById(inningsId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Innings not found with ID: " + inningsId));
    }

    /** Who bowled in each over (0-based); more than one if a bowler was replaced. */
    private Map<Integer, java.util.Set<Long>> bowlersByOver(Long inningsId) {

        Map<Integer, java.util.Set<Long>> overs = new HashMap<>();
        int legalBalls = 0;

        for (BallDelivery d : deliveryRepository
                .findByInningsIdOrderByDeliveryNumberAsc(inningsId)) {
            // A retirement is recorded between balls; nobody bowled it.
            if (d.getDismissalType() != null
                    && d.getDismissalType().startsWith("RETIRED")) {
                continue;
            }
            overs.computeIfAbsent(legalBalls / 6, k -> new java.util.HashSet<>())
                    .add(d.getBowler().getId());
            if (d.isLegalDelivery()) {
                legalBalls++;
            }
        }
        return overs;
    }

    /** Overs each bowler has bowled in, counting a part over as one. */
    private Map<Long, Integer> oversByBowler(Innings innings) {

        Map<Long, Integer> counts = new HashMap<>();
        bowlersByOver(innings.getId()).values().forEach(bowlers ->
                bowlers.forEach(id -> counts.merge(id, 1, Integer::sum)));
        return counts;
    }

    private java.util.Set<Long> previousOverBowlers(Innings innings) {

        if (!innings.getMatch().isConsecutiveOverRestriction()) {
            return java.util.Set.of();
        }
        return bowlersByOver(innings.getId())
                .getOrDefault(innings.getLegalBalls() / 6 - 1, java.util.Set.of());
    }

    private boolean hasReachedQuota(Innings innings,
            Map<Long, Integer> oversByBowler, Long bowlerId) {

        Integer max = innings.getMatch().getMaxOversPerBowler();
        return max != null && oversByBowler.getOrDefault(bowlerId, 0) >= max;
    }

}
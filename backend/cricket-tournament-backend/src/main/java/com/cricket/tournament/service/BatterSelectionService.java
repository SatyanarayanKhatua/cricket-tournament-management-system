package com.cricket.tournament.service;

import com.cricket.tournament.entity.Innings;
import com.cricket.tournament.entity.Player;
import com.cricket.tournament.enums.InningsStatus;
import com.cricket.tournament.repository.BallDeliveryRepository;
import com.cricket.tournament.repository.InningsRepository;
import com.cricket.tournament.repository.PlayerRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Second step of a wicket: after the fall of a wicket is recorded the scorer
 * names the next batter, who takes the end the dismissed batter left empty.
 */
@Service
public class BatterSelectionService {

    private final InningsRepository inningsRepository;
    private final PlayerRepository playerRepository;
    private final BallDeliveryRepository deliveryRepository;
    private final MatchSetupService matchSetupService;
    private final ApplicationEventPublisher events;

    public BatterSelectionService(
            InningsRepository inningsRepository,
            PlayerRepository playerRepository,
            BallDeliveryRepository deliveryRepository,
            MatchSetupService matchSetupService,
            ApplicationEventPublisher events) {

        this.inningsRepository = inningsRepository;
        this.playerRepository = playerRepository;
        this.deliveryRepository = deliveryRepository;
        this.matchSetupService = matchSetupService;
        this.events = events;
    }

    @Transactional
    public void selectBatter(Long inningsId, Long batterId) {

        Innings innings = inningsRepository.findById(inningsId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Innings not found with ID: " + inningsId));

        if (innings.getStatus() != InningsStatus.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot select a batter because the innings is not in progress");
        }

        if (!innings.isBatterSelectionRequired()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A new batter is not required at this time");
        }

        Player batter = playerRepository.findById(batterId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Player not found with ID: " + batterId));

        if (!batter.getTeam().getId().equals(innings.getBattingTeam().getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Incoming batter must belong to the batting team");
        }

        matchSetupService.requireInPlayingXi(innings.getMatch().getId(), batter);

        Player striker = innings.getStriker();
        Player nonStriker = innings.getNonStriker();
        if ((striker != null && striker.getId().equals(batterId))
                || (nonStriker != null && nonStriker.getId().equals(batterId))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Incoming batter is already at the crease");
        }

        boolean dismissedBefore = deliveryRepository
                .findByInningsIdOrderByDeliveryNumberAsc(inningsId).stream()
                .anyMatch(d -> d.getDismissedPlayer() != null
                        && d.getDismissedPlayer().getId().equals(batterId)
                        && !"RETIRED_HURT".equalsIgnoreCase(d.getDismissalType()));
        if (dismissedBefore) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A previously dismissed batter cannot return to the crease");
        }

        // The batter takes whichever end the wicket left empty.
        if (striker == null) {
            innings.setStriker(batter);
        } else if (nonStriker == null) {
            innings.setNonStriker(batter);
        } else {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Both batting ends are already filled");
        }

        innings.setBatterSelectionRequired(false);
        inningsRepository.save(innings);
        events.publishEvent(new MatchChangedEvent(innings.getMatch().getId()));
    }
}

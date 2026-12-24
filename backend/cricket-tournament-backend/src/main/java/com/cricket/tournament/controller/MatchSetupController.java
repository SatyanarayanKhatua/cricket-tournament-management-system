package com.cricket.tournament.controller;

import org.springframework.web.bind.annotation.*;

import com.cricket.tournament.dto.MatchResponse;
import com.cricket.tournament.dto.PlayerOfMatchRequest;
import com.cricket.tournament.dto.PlayingXiRequest;
import com.cricket.tournament.dto.PlayingXiResponse;
import com.cricket.tournament.dto.SubstitutionRequest;
import com.cricket.tournament.dto.TossRequest;
import com.cricket.tournament.service.MatchSetupService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/matches/{matchId}")
public class MatchSetupController {

    private final MatchSetupService setupService;

    public MatchSetupController(MatchSetupService setupService) {
        this.setupService = setupService;
    }

    @PostMapping("/toss")
    public MatchResponse recordToss(@PathVariable Long matchId,
            @Valid @RequestBody TossRequest request) {
        return setupService.recordToss(matchId, request);
    }

    @PutMapping("/playing-xi")
    public PlayingXiResponse setPlayingXi(@PathVariable Long matchId,
            @Valid @RequestBody PlayingXiRequest request) {
        return setupService.setPlayingXi(matchId, request);
    }

    @GetMapping("/playing-xi")
    public PlayingXiResponse getPlayingXi(@PathVariable Long matchId) {
        return setupService.getPlayingXi(matchId);
    }

    @PostMapping("/substitutions")
    public PlayingXiResponse substitute(@PathVariable Long matchId,
            @Valid @RequestBody SubstitutionRequest request) {
        return setupService.substitute(matchId, request);
    }

    // Close a finished match: from now on no ball can be undone
    @PostMapping("/finalise")
    public MatchResponse finalise(@PathVariable Long matchId) {
        return setupService.finaliseResult(matchId);
    }

    @PutMapping("/player-of-the-match")
    public MatchResponse setPlayerOfTheMatch(@PathVariable Long matchId,
            @Valid @RequestBody PlayerOfMatchRequest request) {
        return setupService.setPlayerOfTheMatch(matchId, request.getPlayerId());
    }
}

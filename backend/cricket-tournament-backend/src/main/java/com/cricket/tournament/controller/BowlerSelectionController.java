package com.cricket.tournament.controller;

import com.cricket.tournament.dto.EligibleBowlerResponse;
import com.cricket.tournament.dto.SelectBowlerRequest;
import com.cricket.tournament.service.BowlerSelectionService;

import jakarta.validation.Valid;


import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/innings/{inningsId}")
public class BowlerSelectionController {

    private final BowlerSelectionService bowlerSelectionService;
    private final com.cricket.tournament.service.BatterSelectionService batterSelectionService;

    public BowlerSelectionController(
            BowlerSelectionService bowlerSelectionService,
            com.cricket.tournament.service.BatterSelectionService batterSelectionService) {
        this.bowlerSelectionService = bowlerSelectionService;
        this.batterSelectionService = batterSelectionService;
    }

    @GetMapping("/eligible-bowlers")
    public List<EligibleBowlerResponse> getEligibleBowlers(
            @PathVariable Long inningsId) {

        return bowlerSelectionService.getEligibleBowlers(inningsId);
    }

    @PutMapping("/bowler")
    public Map<String, String> selectBowler(
            @PathVariable Long inningsId,
            @Valid @RequestBody SelectBowlerRequest request) {

        bowlerSelectionService.selectBowler(
                inningsId,
                request.getBowlerId());

        return Map.of(
                "message", "Next bowler selected successfully");
    }

    // Second step of a wicket: name the batter who comes in.
    @PutMapping("/batter")
    public Map<String, String> selectBatter(
            @PathVariable Long inningsId,
            @Valid @RequestBody com.cricket.tournament.dto.SelectBatterRequest request) {

        batterSelectionService.selectBatter(inningsId, request.getBatterId());

        return Map.of("message", "Next batter selected successfully");
    }

    // Finish an over with a different bowler (injury, suspension).
    @GetMapping("/replacement-bowlers")
    public List<EligibleBowlerResponse> getReplacementBowlers(
            @PathVariable Long inningsId) {

        return bowlerSelectionService.getReplacementBowlers(inningsId);
    }

    @PostMapping("/bowler/replacement")
    public Map<String, String> replaceBowler(
            @PathVariable Long inningsId,
            @Valid @RequestBody SelectBowlerRequest request) {

        bowlerSelectionService.replaceBowler(inningsId, request.getBowlerId());

        return Map.of("message", "Bowler replaced successfully");
    }
}

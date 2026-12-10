package com.cricket.tournament.controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.cricket.tournament.dto.FallOfWicketResponse;
import com.cricket.tournament.dto.PartnershipResponse;
import com.cricket.tournament.dto.PlayerStatsResponse;
import com.cricket.tournament.service.StatsService;

@RestController
@RequestMapping("/api")
public class StatsController {

    private final StatsService statsService;

    public StatsController(StatsService statsService) {
        this.statsService = statsService;
    }

    // Batting, bowling and fielding totals across every match the player played
    @GetMapping("/players/{playerId}/stats")
    public PlayerStatsResponse playerStats(@PathVariable Long playerId) {
        return statsService.getPlayerStats(playerId);
    }

    // Leaderboards within a tournament
    @GetMapping("/tournaments/{tournamentId}/stats/top-batters")
    public List<PlayerStatsResponse> topBatters(@PathVariable Long tournamentId,
            @RequestParam(defaultValue = "10") int limit) {
        return statsService.topBatters(tournamentId, limit);
    }

    @GetMapping("/tournaments/{tournamentId}/stats/top-bowlers")
    public List<PlayerStatsResponse> topBowlers(@PathVariable Long tournamentId,
            @RequestParam(defaultValue = "10") int limit) {
        return statsService.topBowlers(tournamentId, limit);
    }

    @GetMapping("/innings/{inningsId}/fall-of-wickets")
    public List<FallOfWicketResponse> fallOfWickets(@PathVariable Long inningsId) {
        return statsService.fallOfWickets(inningsId);
    }

    @GetMapping("/innings/{inningsId}/partnerships")
    public List<PartnershipResponse> partnerships(@PathVariable Long inningsId) {
        return statsService.partnerships(inningsId);
    }
}

package com.cricket.tournament.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import com.cricket.tournament.dto.MatchRequest;
import com.cricket.tournament.dto.MatchResponse;
import com.cricket.tournament.service.MatchService;

import com.cricket.tournament.dto.OversRevisionRequest;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class MatchController {

    private final MatchService matchService;
    private final com.cricket.tournament.security.AdminVerificationService adminVerification;

    public MatchController(MatchService matchService,
            com.cricket.tournament.security.AdminVerificationService adminVerification) {
        this.matchService = matchService;
        this.adminVerification = adminVerification;
    }

    // Schedule a match under a tournament
    @PostMapping("/tournaments/{tournamentId}/matches")
    @ResponseStatus(HttpStatus.CREATED)
    public MatchResponse createMatch(
            @PathVariable Long tournamentId,
            @Valid @RequestBody MatchRequest request) {

        return matchService.createMatch(tournamentId, request);
    }

    // Retrieve all matches belonging to a tournament
    @GetMapping("/tournaments/{tournamentId}/matches")
    public org.springframework.http.ResponseEntity<List<MatchResponse>> getMatchesByTournament(
            @PathVariable Long tournamentId,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {

        return com.cricket.tournament.util.PageUtil.respond(
                matchService.getMatchesByTournament(tournamentId), page, size);
    }

    // Matches across all tournaments, e.g. ?status=LIVE for the home page
    @GetMapping("/matches")
    public org.springframework.http.ResponseEntity<List<MatchResponse>> getMatches(
            @RequestParam(required = false) com.cricket.tournament.enums.MatchStatus status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {

        return com.cricket.tournament.util.PageUtil.respond(
                matchService.getMatches(status), page, size);
    }

    // Edit a match that has not started
    @PutMapping("/matches/{matchId}")
    public MatchResponse updateMatch(
            @PathVariable Long matchId,
            @Valid @RequestBody MatchRequest request) {

        return matchService.updateMatch(matchId, request);
    }

    // Delete a match that was never played
    @DeleteMapping("/matches/{matchId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMatch(@PathVariable Long matchId) {
        matchService.deleteMatch(matchId);
    }

    // Retrieve one match by ID
    @GetMapping("/matches/{matchId}")
    public MatchResponse getMatchById(
            @PathVariable Long matchId) {

        return matchService.getMatchById(matchId);
    }
    
    // FR-21: update configurable rules before the match starts
    @PatchMapping("/matches/{matchId}/rules")
    public MatchResponse updateRules(
            @PathVariable Long matchId,
            @Valid @RequestBody com.cricket.tournament.dto.MatchRulesRequest request) {
        return matchService.updateRules(matchId, request);
    }

    // Test matches: a session has ended (lunch/tea/stumps)
    @PostMapping("/matches/{matchId}/end-session")
    public MatchResponse endSession(@PathVariable Long matchId) {
        return matchService.endSession(matchId);
    }

    // Test matches: stumps, move on to the next day
    @PostMapping("/matches/{matchId}/next-day")
    public MatchResponse nextDay(@PathVariable Long matchId) {
        return matchService.nextDay(matchId);
    }

    // Limited overs: record the revised target supplied by the umpires
    @PatchMapping("/matches/{matchId}/revised-target")
    public MatchResponse setRevisedTarget(@PathVariable Long matchId,
            @Valid @RequestBody com.cricket.tournament.dto.RevisedTargetRequest request) {
        return matchService.setRevisedTarget(matchId, request);
    }

    // Test matches: make the other side follow on (lead of 200+ runs)
    @PostMapping("/matches/{matchId}/follow-on")
    public MatchResponse enforceFollowOn(@PathVariable Long matchId) {
        return matchService.enforceFollowOn(matchId);
    }

    // Abandon a scheduled or live match (rain, forfeit, etc.). A scorer may start it, but it needs a
    // reason and the user ID and password of an administrator.
    @PostMapping("/matches/{matchId}/cancel")
    public MatchResponse cancelMatch(
            @PathVariable Long matchId,
            @Valid @RequestBody com.cricket.tournament.dto.CancelMatchRequest request,
            jakarta.servlet.http.HttpServletRequest http) {
        String admin = adminVerification.verify(
                request.getAdminUsername(), request.getAdminPassword(), http.getRemoteAddr());
        return matchService.cancelMatch(matchId, request.getReason(), admin);
    }

    // End a Test match as a draw (time ran out).
    @PostMapping("/matches/{matchId}/draw")
    public MatchResponse declareDraw(@PathVariable Long matchId) {
        return matchService.declareDraw(matchId);
    }

 // Optional: Reduce overs due to rain, bad light, or another interruption
    @PatchMapping("/matches/{matchId}/overs")
    public MatchResponse reviseOvers(
            @PathVariable Long matchId,
            @Valid @RequestBody OversRevisionRequest request) {

        return matchService.reviseOvers(matchId, request);
    }
}
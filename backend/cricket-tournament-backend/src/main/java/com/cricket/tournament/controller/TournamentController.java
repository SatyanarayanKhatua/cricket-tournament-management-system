package com.cricket.tournament.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

import com.cricket.tournament.dto.TournamentRequest;
import com.cricket.tournament.dto.TournamentResponse;
import com.cricket.tournament.service.TournamentService;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/tournaments")
public class TournamentController {

    private final TournamentService tournamentService;

    public TournamentController(TournamentService tournamentService) {
        this.tournamentService = tournamentService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TournamentResponse createTournament(
            @Valid @RequestBody TournamentRequest tournament) {

        return tournamentService.createTournament(tournament);
    }

    @GetMapping
    public org.springframework.http.ResponseEntity<List<TournamentResponse>> getAllTournaments(
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer size) {
        return com.cricket.tournament.util.PageUtil.respond(
                tournamentService.getAllTournaments(), page, size);
    }

    @GetMapping("/{id}")
    public TournamentResponse getTournamentById(@PathVariable Long id) {
        return tournamentService.getTournamentById(id);
    }
    
    @PutMapping("/{id}")
    public TournamentResponse updateTournament(
            @PathVariable Long id,
            @Valid @RequestBody TournamentRequest tournament) {

        return tournamentService.updateTournament(id, tournament);
    }
    
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTournament(@PathVariable Long id) {
        tournamentService.deleteTournament(id);
    }
}
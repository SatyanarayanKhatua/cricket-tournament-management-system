package com.cricket.tournament.controller;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.cricket.tournament.service.LiveUpdateService;

@RestController
@RequestMapping("/api/matches/{matchId}")
public class LiveController {

    private final LiveUpdateService liveUpdateService;

    public LiveController(LiveUpdateService liveUpdateService) {
        this.liveUpdateService = liveUpdateService;
    }

    // Live scoreboard stream (server-sent events); public, read-only
    @GetMapping(value = "/live", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter live(@PathVariable Long matchId) {
        return liveUpdateService.subscribe(matchId);
    }
}

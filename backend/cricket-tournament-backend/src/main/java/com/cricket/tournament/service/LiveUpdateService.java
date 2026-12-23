package com.cricket.tournament.service;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Server-sent events for live scoreboards. A client opens
 * GET /api/matches/{id}/live and receives a "snapshot" event, then an "update"
 * event (match + innings) after every committed change to that match.
 */
@Service
public class LiveUpdateService {

    private static final Logger log = LoggerFactory.getLogger(LiveUpdateService.class);
    private static final long TIMEOUT_MS = 30L * 60 * 1000;

    private final Map<Long, List<SseEmitter>> emitters = new ConcurrentHashMap<>();
    private final MatchService matchService;
    private final InningsService inningsService;
    private final CommentService commentService;

    private final int maxConnections;

    public LiveUpdateService(MatchService matchService, InningsService inningsService,
            CommentService commentService,
            @Value("${app.live.max-connections:500}") int maxConnections) {
        this.matchService = matchService;
        this.inningsService = inningsService;
        this.commentService = commentService;
        this.maxConnections = maxConnections;
    }

    public SseEmitter subscribe(Long matchId) {

        Object snapshot = payload(matchId);          // 404 if the match is unknown

        int open = emitters.values().stream().mapToInt(List::size).sum();
        if (open >= maxConnections) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Too many live viewers right now. Please retry shortly.");
        }

        SseEmitter emitter = new SseEmitter(TIMEOUT_MS);
        List<SseEmitter> list = emitters.computeIfAbsent(matchId, k -> new CopyOnWriteArrayList<>());
        list.add(emitter);
        emitter.onCompletion(() -> list.remove(emitter));
        emitter.onTimeout(() -> list.remove(emitter));
        emitter.onError(e -> list.remove(emitter));

        send(emitter, list, "snapshot", snapshot);
        return emitter;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onMatchChanged(MatchChangedEvent event) {

        List<SseEmitter> list = emitters.get(event.matchId());
        if (list == null || list.isEmpty()) {
            return;
        }

        Object payload;
        try {
            payload = payload(event.matchId());
        } catch (RuntimeException e) {
            log.debug("Skipping live update for match {}", event.matchId(), e);
            return;
        }
        for (SseEmitter emitter : list) {
            send(emitter, list, "update", payload);
        }
    }

    /**
     * Sends an SSE comment to every open stream. Free hosts and proxies close connections
     * that stay silent for about a minute, and a match can go quiet between balls.
     */
    @Scheduled(fixedDelayString = "${app.live.heartbeat-ms:20000}")
    public void heartbeat() {
        emitters.forEach((matchId, list) -> {
            for (SseEmitter emitter : list) {
                try {
                    emitter.send(SseEmitter.event().comment("ping"));
                } catch (IOException | IllegalStateException e) {
                    list.remove(emitter);
                }
            }
            if (list.isEmpty()) {
                emitters.remove(matchId, list);
            }
        });
    }

    private Object payload(Long matchId) {
        return Map.of("match", matchService.getMatchById(matchId),
                "innings", inningsService.getInningsByMatch(matchId),
                "comments", commentService.list(matchId));
    }

    private void send(SseEmitter emitter, List<SseEmitter> list, String name, Object data) {
        try {
            emitter.send(SseEmitter.event().name(name)
                    .data(data, MediaType.APPLICATION_JSON));
        } catch (IOException | IllegalStateException e) {
            list.remove(emitter);
        }
    }
}

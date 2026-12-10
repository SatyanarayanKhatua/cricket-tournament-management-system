package com.cricket.tournament.service;

/** Published inside a transaction whenever a match's visible state changes. */
public record MatchChangedEvent(Long matchId) {
}

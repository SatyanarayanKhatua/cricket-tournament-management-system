package com.cricket.tournament.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.cricket.tournament.entity.MatchPlayer;

public interface MatchPlayerRepository extends JpaRepository<MatchPlayer, Long> {

    List<MatchPlayer> findByMatchId(Long matchId);

    List<MatchPlayer> findByMatchIdAndTeamId(Long matchId, Long teamId);

    Optional<MatchPlayer> findByMatchIdAndPlayerId(Long matchId, Long playerId);

    boolean existsByMatchId(Long matchId);

    void deleteByMatchId(Long matchId);
}

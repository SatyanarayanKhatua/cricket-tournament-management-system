package com.cricket.tournament.repository;

import com.cricket.tournament.entity.BallDelivery;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface BallDeliveryRepository
        extends JpaRepository<BallDelivery, Long> {

    List<BallDelivery> findByInningsIdOrderByDeliveryNumberAsc(
            Long inningsId
    );

    Optional<BallDelivery> findTopByInningsIdOrderByDeliveryNumberDesc(
            Long inningsId
    );

    boolean existsByInningsIdAndDeliveryNumber(
            Long inningsId,
            int deliveryNumber
    );
    boolean existsByInningsIdAndDeliveryNumberGreaterThan(
            Long inningsId, int deliveryNumber);
    long countByInningsId(Long inningsId);

    // All deliveries of a tournament, grouped by innings in delivery order.
    @org.springframework.data.jpa.repository.Query(
            "select d from BallDelivery d where d.innings.match.tournament.id = :tid"
            + " order by d.innings.id, d.deliveryNumber")
    List<BallDelivery> findByTournament(
            @org.springframework.data.repository.query.Param("tid") Long tournamentId);

    // Every delivery a player batted, bowled, was dismissed or fielded in.
    @org.springframework.data.jpa.repository.Query(
            "select d from BallDelivery d where d.striker.id = :id or d.nonStriker.id = :id"
            + " or d.bowler.id = :id or d.dismissedPlayer.id = :id or d.fielder.id = :id"
            + " order by d.innings.id, d.deliveryNumber")
    List<BallDelivery> findInvolving(
            @org.springframework.data.repository.query.Param("id") Long playerId);

    // Has the player already batted (at either end) or bowled in this match?
    @org.springframework.data.jpa.repository.Query(
            "select count(d) > 0 from BallDelivery d where d.innings.match.id = :mid"
            + " and (d.striker.id = :id or d.nonStriker.id = :id or d.bowler.id = :id)")
    boolean hasBattedOrBowledInMatch(
            @org.springframework.data.repository.query.Param("mid") Long matchId,
            @org.springframework.data.repository.query.Param("id") Long playerId);

    // Has the player taken part in any recorded delivery?
    @org.springframework.data.jpa.repository.Query(
            "select count(d) > 0 from BallDelivery d where d.striker.id = :id"
            + " or d.nonStriker.id = :id or d.bowler.id = :id"
            + " or d.dismissedPlayer.id = :id or d.fielder.id = :id")
    boolean existsByPlayerInvolved(
            @org.springframework.data.repository.query.Param("id") Long playerId);
}
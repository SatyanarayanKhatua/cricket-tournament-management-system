package com.cricket.tournament.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A note the scorer posts on its own (a break, rain, a milestone), not tied to a ball.
 * It remembers the innings and the last ball bowled at that moment, so it can be shown in
 * the right place of the ball-by-ball commentary.
 */
@Entity
@Table(name = "match_comments")
public class MatchComment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "match_id", nullable = false)
    private Match match;

    @Column(name = "innings_id")
    private Long inningsId;

    @Column(name = "after_delivery_number", nullable = false)
    private int afterDeliveryNumber;

    @Column(nullable = false, length = 500)
    private String body;

    @Column(nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public MatchComment() {
    }

    public MatchComment(Match match, Long inningsId, int afterDeliveryNumber, String body) {
        this.match = match;
        this.inningsId = inningsId;
        this.afterDeliveryNumber = afterDeliveryNumber;
        this.body = body;
    }

    public Long getId() { return id; }
    public Match getMatch() { return match; }
    public Long getInningsId() { return inningsId; }
    public int getAfterDeliveryNumber() { return afterDeliveryNumber; }
    public String getBody() { return body; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}

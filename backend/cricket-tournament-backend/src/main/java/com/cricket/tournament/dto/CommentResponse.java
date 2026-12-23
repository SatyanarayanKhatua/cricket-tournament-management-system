package com.cricket.tournament.dto;

import java.time.LocalDateTime;

public class CommentResponse {

    private final Long id;
    private final Long inningsId;
    private final int afterDeliveryNumber;
    private final String text;
    private final LocalDateTime createdAt;

    public CommentResponse(Long id, Long inningsId, int afterDeliveryNumber, String text, LocalDateTime createdAt) {
        this.id = id;
        this.inningsId = inningsId;
        this.afterDeliveryNumber = afterDeliveryNumber;
        this.text = text;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public Long getInningsId() { return inningsId; }
    public int getAfterDeliveryNumber() { return afterDeliveryNumber; }
    public String getText() { return text; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}

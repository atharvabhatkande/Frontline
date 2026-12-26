package com.atharva.frontline.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

public record ChatMessageResponse(Long id, String ticketNumber, String message, Sender sender,
                                  LocalDateTime createdAt, UUID clientMessageId) {
    public record Sender(String accountType, Long accountId, String displayName, String role) {}
}

package com.atharva.frontline.events;

import com.atharva.frontline.enums.Priority;
import com.atharva.frontline.enums.TicketStatus;

import java.time.Instant;

public record TicketChangedEvent(Type type, Long ticketId, String ticketNumber, String subject, Priority priority,
                                 TicketStatus status, Instant occurredAt) {
    public enum Type {
        CREATED, ASSIGNED, REASSIGNED, STATUS_CHANGED, PRIORITY_CHANGED, FEEDBACK_SUBMITTED
    }
}

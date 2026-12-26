package com.atharva.frontline.enums;

public enum TicketStatus {
    OPEN, ASSIGNED, IN_PROGRESS, RESOLVED, CLOSED, RE_OPENED;

    public boolean isFinished() {
        return this == RESOLVED || this == CLOSED;
    }
}

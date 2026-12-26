package com.atharva.frontline.dto.response;

import com.atharva.frontline.enums.TicketStatus;

import java.time.LocalDateTime;

public record TicketHistoryResponse(TicketStatus fromStatus, TicketStatus status, String resolutionComment,
                                    LocalDateTime createdAt) {}

package com.atharva.frontline.dto.response;

import com.atharva.frontline.enums.Priority;
import com.atharva.frontline.enums.TicketCategory;
import com.atharva.frontline.enums.TicketStatus;

import java.time.LocalDateTime;

public record ManagerTicketResponse(String ticketNumber, String subject, TicketCategory category, TicketStatus ticketStatus,
                                    Priority priority, Long agentId, String assignedAgentEmail, LocalDateTime createdAt,
                                    LocalDateTime updatedAt) {}

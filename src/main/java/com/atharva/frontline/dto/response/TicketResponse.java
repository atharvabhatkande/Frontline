package com.atharva.frontline.dto.response;

import com.atharva.frontline.enums.TicketStatus;
import com.atharva.frontline.enums.Priority;
import com.atharva.frontline.enums.TicketCategory;
import lombok.*;
import java.time.LocalDateTime;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class TicketResponse {
    private String ticketNumber;
    private String subject;
    private String description;
    private TicketStatus ticketStatus;
    private String assignedAgentEmail;
    private Long assignedAgentId;
    private Priority priority;
    private TicketCategory category;
    private LocalDateTime assignedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime resolvedAt;
    private LocalDateTime closedAt;
    private String resolutionComment;
    private Requester requester;

    public record Requester(String firstName, String lastName, String email) {}
}

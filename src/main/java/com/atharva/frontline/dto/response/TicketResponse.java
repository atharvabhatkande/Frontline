package com.atharva.frontline.dto.response;

import com.atharva.frontline.enums.TicketStatus;
import lombok.*;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class TicketResponse {
    private String subject;
    private String description;
    private TicketStatus ticketStatus;
    private String assignedAgentEmail;
}

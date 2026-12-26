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
public class AgentAssignedTaskResponse {

    private String ticketNo;
    private TicketStatus status;
    private String subject;
    private Priority priority;
    private TicketCategory category;
    private LocalDateTime assignedAt;
    private LocalDateTime updatedAt;
    private Long assignedById;

}

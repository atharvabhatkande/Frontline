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
public class AllTicketResponse {

    private String ticketNumber;
    private String subject;
    private String description;
    private TicketStatus ticketStatus;
    private Priority priority;
    private TicketCategory category;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

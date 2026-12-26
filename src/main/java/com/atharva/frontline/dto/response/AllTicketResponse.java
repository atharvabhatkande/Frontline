package com.atharva.frontline.dto.response;

import com.atharva.frontline.enums.TicketStatus;
import lombok.*;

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
}

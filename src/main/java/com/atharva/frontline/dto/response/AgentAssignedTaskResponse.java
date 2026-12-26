package com.atharva.frontline.dto.response;

import com.atharva.frontline.enums.TicketStatus;
import lombok.*;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class AgentAssignedTaskResponse {

    private String ticketNo;
    private TicketStatus status;

}

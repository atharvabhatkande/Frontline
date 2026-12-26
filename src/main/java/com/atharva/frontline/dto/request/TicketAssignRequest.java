package com.atharva.frontline.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.*;

import static com.atharva.frontline.constants.ValidationConstants.NOT_NULL;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class TicketAssignRequest{
    @NotNull(message = NOT_NULL)
    @Positive
    private Long agentId;
    @NotBlank
    @Size(max = 100)
    private String ticketNo;
    @Positive
    private Long expectedAgentId;
}

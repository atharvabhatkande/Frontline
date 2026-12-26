package com.atharva.frontline.dto.request;

import com.atharva.frontline.enums.Priority;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import static com.atharva.frontline.constants.ValidationConstants.NOT_NULL;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class TicketUpdateRequest {
    @NotBlank
    @Size(max = 100)
    private String ticketNo;
    @NotNull(message = NOT_NULL)
    private Priority priority;
}

package com.atharva.frontline.dto.request;

import com.atharva.frontline.enums.TicketCategory;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import static com.atharva.frontline.constants.ValidationConstants.NOT_BLANK;
import static com.atharva.frontline.constants.ValidationConstants.NOT_NULL;


@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class OpenTicketRequest {
    @NotBlank(message = NOT_BLANK)
    @NotNull(message = NOT_NULL)
    @Size(max = 10000)
    private String description;
    @NotBlank(message = NOT_BLANK)
    @NotNull(message = NOT_NULL)
    @Size(max = 255)
    private String subject;

    private TicketCategory category;
}

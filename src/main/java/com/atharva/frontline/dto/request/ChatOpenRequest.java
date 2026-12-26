package com.atharva.frontline.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ChatOpenRequest {

    @NotBlank
    @Size(max = 100)
    private String ticketNo;
    @Size(max = 4000)
    private String message;
}

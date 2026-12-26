package com.atharva.frontline.dto.request;


import com.atharva.frontline.enums.RoleType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import static com.atharva.frontline.constants.ValidationConstants.EMAIL;
import static com.atharva.frontline.constants.ValidationConstants.NOT_NULL;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class InvitationRequest {
    @Email(message = EMAIL)
    @NotBlank
    @Size(max = 255)
    private String email;
    @NotNull(message = NOT_NULL)
    private RoleType role;

}

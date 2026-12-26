package com.atharva.frontline.dto.response;

import com.atharva.frontline.enums.RoleType;
import lombok.*;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class LoginResponseTokens {

    private String accessToken;
    private String refreshToken;
    private RoleType role;
}

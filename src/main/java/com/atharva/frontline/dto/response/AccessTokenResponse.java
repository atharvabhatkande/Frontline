package com.atharva.frontline.dto.response;

import com.atharva.frontline.enums.RoleType;

public record AccessTokenResponse(String accessToken, String refreshToken, RoleType role) {}

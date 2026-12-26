package com.atharva.frontline.dto.response;

import com.atharva.frontline.enums.RoleType;

public record StaffAccountResponse(Long id, String username, RoleType role, boolean enabled) {}

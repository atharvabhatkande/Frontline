package com.atharva.frontline.dto.response;

import com.atharva.frontline.enums.RoleType;

import java.time.Instant;
import java.time.LocalDateTime;

public record InvitationSummary(Long id, String email, RoleType role, LocalDateTime createdAt, Instant expiresAt) {}

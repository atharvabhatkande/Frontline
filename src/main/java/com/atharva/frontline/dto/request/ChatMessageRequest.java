package com.atharva.frontline.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record ChatMessageRequest(@NotBlank @Size(max = 4000) String message, UUID clientMessageId) {}

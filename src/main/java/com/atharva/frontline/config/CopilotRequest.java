package com.atharva.frontline.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CopilotRequest(@NotBlank @Size(max = 100) String ticketNo,
                             @NotBlank @Size(max = 4000) String message) {}

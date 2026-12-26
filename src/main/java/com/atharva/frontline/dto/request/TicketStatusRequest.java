package com.atharva.frontline.dto.request;

import com.atharva.frontline.enums.TicketStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TicketStatusRequest(@NotNull TicketStatus expectedStatus, @NotNull TicketStatus status,
                                  @Size(max = 1000) String resolutionComment) {}

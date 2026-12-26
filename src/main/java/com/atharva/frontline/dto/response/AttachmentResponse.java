package com.atharva.frontline.dto.response;

import java.time.LocalDateTime;
import java.util.UUID;

public record AttachmentResponse(UUID id, Long messageId, String fileName, String contentType, long sizeBytes,
                                 LocalDateTime createdAt) {}

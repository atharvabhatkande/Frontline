package com.atharva.frontline.dto.response;

import java.time.Instant;

public record ErrorResponse(String message, Instant time, Integer statusCode, String field) {
    public ErrorResponse(String message, Integer statusCode) {
        this(message, Instant.now(), statusCode, null);
    }
}

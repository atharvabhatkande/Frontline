package com.atharva.frontline.dto.response;

import java.time.LocalDateTime;

public record FeedbackResponse(Integer rating, String description, LocalDateTime createdAt) {}

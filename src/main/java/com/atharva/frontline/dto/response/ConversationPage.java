package com.atharva.frontline.dto.response;

import java.util.List;

public record ConversationPage(List<ChatMessageResponse> data, long nextAfterId, boolean hasMore) {}

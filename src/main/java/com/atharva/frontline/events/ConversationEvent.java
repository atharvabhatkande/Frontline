package com.atharva.frontline.events;

import com.atharva.frontline.dto.response.AttachmentResponse;
import com.atharva.frontline.dto.response.ChatMessageResponse;

public record ConversationEvent(Type type, String ticketNumber, ChatMessageResponse message,
                                AttachmentResponse attachment) {
    public enum Type {
        MESSAGE_CREATED, ATTACHMENT_ADDED
    }
}

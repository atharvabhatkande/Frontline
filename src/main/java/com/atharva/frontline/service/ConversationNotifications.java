package com.atharva.frontline.service;

import com.atharva.frontline.events.ConversationEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;

import static com.atharva.frontline.config.WebSocketConfig.CONVERSATION_PREFIX;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConversationNotifications {
    private final SimpMessagingTemplate messaging;

    @TransactionalEventListener
    public void deliver(ConversationEvent event) {
        try {
            messaging.convertAndSend(CONVERSATION_PREFIX + event.ticketNumber(), event);
        } catch (MessagingException e) {
            log.warn("Conversation notification could not be delivered");
        }
    }
}

package com.atharva.frontline.service;

import com.atharva.frontline.dto.request.EmailRequest;
import com.atharva.frontline.entity.Customer;
import com.atharva.frontline.entity.Ticket;
import com.atharva.frontline.enums.TicketStatus;
import com.atharva.frontline.events.TicketChangedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;

import static com.atharva.frontline.config.WebSocketConfig.MANAGER_TOPIC;
import static com.atharva.frontline.config.WebSocketConfig.TICKET_QUEUE;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {
    private final SimpMessagingTemplate messaging;
    private final ApplicationEventPublisher events;
    private final EmailService emailService;

    public void ticketChanged(TicketChangedEvent.Type type, Ticket ticket, Long agentId, Long previousAgentId) {
        var change = new TicketChangedEvent(type, ticket.getId(), ticket.getTicketNo(), ticket.getSubject(),
                ticket.getPriority(), ticket.getTicketStatus(), Instant.now());
        Customer customer = ticket.getCustomer();
        events.publishEvent(new Delivery(change, customer == null ? null : customer.getId(),
                customer == null ? null : customer.getUsername(), agentId, previousAgentId));
    }

    @TransactionalEventListener
    public void deliver(Delivery delivery) {
        TicketChangedEvent change = delivery.change();
        try {
            messaging.convertAndSend(MANAGER_TOPIC, change);
            sendPrivate("customer:", delivery.customerId(), change.type().name(), change);
            sendPrivate("employee:", delivery.agentId(), change.type().name(), change);
            sendPrivate("employee:", delivery.previousAgentId(), "REMOVED", change);
        } catch (MessagingException e) {
            log.warn("Ticket queue notification failed for ticket ID {}", change.ticketId());
        }

        String emailMessage = switch (change.type()) {
            case CREATED -> "We received ticket " + change.ticketNumber() + ".";
            case ASSIGNED, REASSIGNED -> "An agent was assigned to ticket " + change.ticketNumber() + ".";
            case STATUS_CHANGED -> change.status() == TicketStatus.RESOLVED
                    ? "Ticket " + change.ticketNumber() + " was resolved. Sign in to review the resolution and leave feedback."
                    : null;
            default -> null;
        };
        if (emailMessage != null && delivery.customerEmail() != null) {
            try {
                emailService.sendEmail(EmailRequest.builder().email(delivery.customerEmail()).message(emailMessage).build());
            } catch (MailException e) {
                log.warn("Ticket email delivery failed for ticket ID {}", change.ticketId());
            }
        }
    }

    private void sendPrivate(String accountPrefix, Long id, String type, TicketChangedEvent change) {
        if (id != null) {
            messaging.convertAndSendToUser(accountPrefix + id, TICKET_QUEUE,
                    new TicketQueueChange(type, change.ticketNumber()));
        }
    }

    public record Delivery(TicketChangedEvent change, Long customerId, String customerEmail,
                           Long agentId, Long previousAgentId) {}

    public record TicketQueueChange(String type, String ticketNumber) {}
}

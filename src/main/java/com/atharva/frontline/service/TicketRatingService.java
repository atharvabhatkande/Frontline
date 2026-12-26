package com.atharva.frontline.service;

import com.atharva.frontline.dto.request.FeedbackRequest;
import com.atharva.frontline.dto.response.FeedbackResponse;
import com.atharva.frontline.dto.response.SingleResponse;
import com.atharva.frontline.entity.Customer;
import com.atharva.frontline.entity.CustomerFeedBack;
import com.atharva.frontline.entity.Ticket;
import com.atharva.frontline.events.TicketChangedEvent.Type;
import com.atharva.frontline.exception.AlreadyExistException;
import com.atharva.frontline.exception.ForbiddenException;
import com.atharva.frontline.exception.NotFoundException;
import com.atharva.frontline.repository.TicketRatingRepository;
import com.atharva.frontline.security.TicketAccess;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static com.atharva.frontline.constants.TicketConstants.FEEDBACK_RECEIVED;
import static com.atharva.frontline.constants.TicketConstants.TICKET_NOT_RESOLVED;

@Service
@RequiredArgsConstructor
public class TicketRatingService {
    private final TicketRatingRepository ratings;
    private final TicketService tickets;
    private final TicketAccess access;
    private final NotificationService notifications;

    @Transactional
    public SingleResponse giveFeedback(FeedbackRequest request, String ticketNo, Customer customer) {
        Ticket ticket = tickets.lockTicket(ticketNo);
        access.requireParticipant(ticket, customer);
        if (!ticket.getTicketStatus().isFinished()) {
            throw new ForbiddenException(TICKET_NOT_RESOLVED);
        }
        if (ratings.existsByTicket_Id(ticket.getId())) {
            throw new AlreadyExistException("Feedback already submitted");
        }
        ratings.save(CustomerFeedBack.builder().ticket(ticket).rating(request.getRating())
                .description(request.getDescription()).build());
        ticket.setUpdatedAt(LocalDateTime.now());
        notifications.ticketChanged(Type.FEEDBACK_SUBMITTED, ticket, null, null);
        return SingleResponse.builder().message(FEEDBACK_RECEIVED).build();
    }

    @Transactional(readOnly = true)
    public FeedbackResponse readFeedback(String ticketNo, UserDetails actor) {
        if (!(actor instanceof Customer) && !access.isManagerActor(actor)) {
            throw new ForbiddenException("Feedback is visible to the customer and managers");
        }
        Ticket ticket = tickets.requireTicketParticipant(ticketNo, actor);
        var feedback = ratings.findFirstByTicket_IdOrderByIdDesc(ticket.getId())
                .orElseThrow(() -> new NotFoundException("Feedback not found"));
        return new FeedbackResponse(feedback.getRating(), feedback.getDescription(), feedback.getCreatedAt());
    }
}

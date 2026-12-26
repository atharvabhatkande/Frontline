package com.atharva.frontline.service;

import com.atharva.frontline.dto.request.FeedbackRequest;
import com.atharva.frontline.dto.response.SingleResponse;
import com.atharva.frontline.entity.CustomerFeedBack;
import com.atharva.frontline.entity.Ticket;
import com.atharva.frontline.enums.TicketStatus;
import com.atharva.frontline.exception.ForbiddenException;
import com.atharva.frontline.exception.NotFoundException;
import com.atharva.frontline.repository.TicketRatingRepository;
import com.atharva.frontline.repository.TicketRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Objects;

import static com.atharva.frontline.constants.ExceptionConstants.NOT_FOUND;
import static com.atharva.frontline.constants.TicketConstants.*;

@Service
@RequiredArgsConstructor
public class TicketRatingService {

    private final TicketRatingRepository ticketRatingRepository;
    private final TicketRepository ticketRepository;
    @Transactional
    public SingleResponse giveFeedback(FeedbackRequest feedbackRequest, String ticketNo) {
        Ticket ticket=ticketRepository.findByTicketNo(ticketNo)
                .orElseThrow(()->new NotFoundException(TICKET+NOT_FOUND));

        if(!Objects.equals(ticket.getTicketStatus().name(), TicketStatus.RESOLVED.name())){
            throw new ForbiddenException(TICKET_NOT_RESOLVED);
        }
        CustomerFeedBack customerFeedBack=CustomerFeedBack.builder()
                .ticket(ticket)
                .rating(feedbackRequest.getRating())
                .build();

        if(!Objects.isNull(feedbackRequest.getDescription())){
            customerFeedBack.setDescription(feedbackRequest.getDescription());
        }

        ticketRatingRepository.save(customerFeedBack);
        return SingleResponse.builder()
                .message(FEEDBACK_RECEIVED)
                .build();
    }
}
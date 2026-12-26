package com.atharva.frontline.mapper;

import com.atharva.frontline.dto.response.AllTicketResponse;
import com.atharva.frontline.dto.response.TicketResponse;
import com.atharva.frontline.entity.Ticket;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class TicketMapper {

    public TicketResponse ticketResponse(Ticket ticket, String ticketAssignment){
        return TicketResponse.builder()
                .subject(ticket.getSubject())
                .description(ticket.getDescription())
                .ticketStatus(ticket.getTicketStatus())
                .assignedAgentEmail(ticketAssignment)
                .build();
    }

    public AllTicketResponse allTicketResponses(Ticket ticket){
        return AllTicketResponse.builder()
                .ticketNumber(ticket.getTicketNo())
                .subject(ticket.getSubject())
                .description(ticket.getDescription())
                .ticketStatus(ticket.getTicketStatus())
                .build();
    }
}

package com.atharva.frontline.mapper;

import com.atharva.frontline.dto.response.AllTicketResponse;
import com.atharva.frontline.dto.response.ManagerTicketResponse;
import com.atharva.frontline.dto.response.TicketResponse;
import com.atharva.frontline.entity.Ticket;
import com.atharva.frontline.entity.TicketAssignment;
import com.atharva.frontline.entity.Users;
import org.springframework.stereotype.Component;

@Component
public class TicketMapper {
    public TicketResponse ticketResponse(Ticket ticket, TicketAssignment assignment, boolean includeRequester) {
        Users agent = assignment == null ? null : assignment.getAgent();
        var customer = includeRequester ? ticket.getCustomer() : null;
        return TicketResponse.builder().ticketNumber(ticket.getTicketNo()).subject(ticket.getSubject())
                .description(ticket.getDescription()).ticketStatus(ticket.getTicketStatus()).priority(ticket.getPriority())
                .category(ticket.getCategory()).assignedAgentId(agent == null ? null : agent.getId())
                .assignedAgentEmail(agent == null ? null : agent.getUsername())
                .assignedAt(assignment == null ? null : assignment.getCreatedAt())
                .createdAt(ticket.getCreatedAt()).updatedAt(ticket.getUpdatedAt()).resolvedAt(ticket.getResolvedAt())
                .closedAt(ticket.getClosedAt()).resolutionComment(ticket.getResolutionComment())
                .requester(customer == null ? null : new TicketResponse.Requester(
                        customer.getFirstName(), customer.getLastName(), customer.getUsername())).build();
    }

    public AllTicketResponse allTicketResponses(Ticket ticket) {
        return AllTicketResponse.builder().ticketNumber(ticket.getTicketNo()).subject(ticket.getSubject())
                .description(ticket.getDescription()).ticketStatus(ticket.getTicketStatus()).priority(ticket.getPriority())
                .category(ticket.getCategory()).createdAt(ticket.getCreatedAt()).updatedAt(ticket.getUpdatedAt()).build();
    }

    public ManagerTicketResponse managerTicket(Ticket ticket, TicketAssignment assignment) {
        Users agent = assignment == null ? null : assignment.getAgent();
        return new ManagerTicketResponse(ticket.getTicketNo(), ticket.getSubject(), ticket.getCategory(),
                ticket.getTicketStatus(), ticket.getPriority(), agent == null ? null : agent.getId(),
                agent == null ? null : agent.getUsername(), ticket.getCreatedAt(), ticket.getUpdatedAt());
    }
}

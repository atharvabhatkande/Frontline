package com.atharva.frontline.mapper;

import com.atharva.frontline.dto.response.AgentAssignedTaskResponse;
import com.atharva.frontline.dto.response.AgentResponse;
import com.atharva.frontline.entity.Ticket;
import com.atharva.frontline.entity.TicketAssignment;
import com.atharva.frontline.entity.Users;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class UserMapper {
    public AgentResponse agentResponse(Users agent, List<TicketAssignment> assignments) {
        return AgentResponse.builder().agentId(agent.getId()).agentUsername(agent.getUsername())
                .ticketsAssigned(assignments.stream().map(this::assignedTaskResponse).toList()).build();
    }

    public AgentAssignedTaskResponse assignedTaskResponse(TicketAssignment assignment) {
        Ticket ticket = assignment.getTicket();
        return AgentAssignedTaskResponse.builder().ticketNo(ticket.getTicketNo()).status(ticket.getTicketStatus())
                .subject(ticket.getSubject()).category(ticket.getCategory()).priority(ticket.getPriority())
                .assignedAt(assignment.getCreatedAt()).updatedAt(ticket.getUpdatedAt())
                .assignedById(assignment.getAssignedBy() == null ? null : assignment.getAssignedBy().getId()).build();
    }
}

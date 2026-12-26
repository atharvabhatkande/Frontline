package com.atharva.frontline.service;

import com.atharva.frontline.dto.request.TicketAssignRequest;
import com.atharva.frontline.dto.response.AgentAssignedTaskResponse;
import com.atharva.frontline.dto.response.PageResponse;
import com.atharva.frontline.dto.response.SingleResponse;
import com.atharva.frontline.entity.Ticket;
import com.atharva.frontline.entity.TicketAssignment;
import com.atharva.frontline.entity.Users;
import com.atharva.frontline.enums.TicketAssignmentStatus;
import com.atharva.frontline.enums.TicketStatus;
import com.atharva.frontline.events.TicketChangedEvent.Type;
import com.atharva.frontline.exception.ForbiddenException;
import com.atharva.frontline.exception.NotFoundException;
import com.atharva.frontline.exception.TicketConflictException;
import com.atharva.frontline.mapper.UserMapper;
import com.atharva.frontline.repository.CustomUsersRepository;
import com.atharva.frontline.repository.TicketAssignmentRepository;
import com.atharva.frontline.security.TicketAccess;
import com.atharva.frontline.util.Paging;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Set;

import static com.atharva.frontline.constants.TicketConstants.*;
import static com.atharva.frontline.enums.RoleType.AGENT;

@Service
@RequiredArgsConstructor
public class TicketAssignmentService {
    private final TicketAssignmentRepository assignments;
    private final CustomUsersRepository users;
    private final TicketService tickets;
    private final NotificationService notifications;
    private final UserMapper mapper;
    private final TicketAccess access;

    @Transactional
    public SingleResponse assignTicketToAgent(TicketAssignRequest request, Users actor) {
        return changeAssignment(request, actor, false);
    }

    @Transactional
    public SingleResponse reAssignTicket(TicketAssignRequest request, Users actor) {
        return changeAssignment(request, actor, true);
    }

    private SingleResponse changeAssignment(TicketAssignRequest request, Users actor, boolean reassignment) {
        access.requireManager(actor);
        Ticket ticket = tickets.lockTicket(request.getTicketNo());
        if (ticket.getTicketStatus().isFinished()) {
            throw new TicketConflictException("Reopen the ticket before changing its assignment");
        }
        TicketAssignment current = tickets.currentAssignment(ticket);
        Long previous = current == null || current.getAgent() == null ? null : current.getAgent().getId();
        if (Objects.equals(previous, request.getAgentId())) {
            return response(reassignment);
        }
        if (reassignment && current == null) {
            throw new TicketConflictException(TICKET_NOT_ASSIGNED);
        }
        if (!reassignment && current != null) {
            throw new TicketConflictException(TICKET_ALREADY_ASSIGNED);
        }
        if (request.getExpectedAgentId() != null && !Objects.equals(previous, request.getExpectedAgentId())) {
            throw new TicketConflictException("Current assignee has changed");
        }

        Users agent = users.findById(request.getAgentId()).orElseThrow(() -> new NotFoundException("Agent not found"));
        if (!agent.isEnabled() || agent.getRole() != AGENT) {
            throw new ForbiddenException("Assignee must be an active agent");
        }

        if (current != null) {
            current.setCurrentAgent(false);
            current.setTicketAssignmentStatus(TicketAssignmentStatus.ESCALATED);
            assignments.flush();
        }
        assignments.save(TicketAssignment.builder().agent(agent).ticket(ticket).assignedBy(actor)
                .ticketAssignmentStatus(TicketAssignmentStatus.ACTIVE).isCurrentAgent(true).build());
        if (ticket.getTicketStatus() == TicketStatus.OPEN || ticket.getTicketStatus() == TicketStatus.RE_OPENED) {
            tickets.recordStatus(ticket, TicketStatus.ASSIGNED, actor, null);
        }
        ticket.setUpdatedAt(LocalDateTime.now());
        notifications.ticketChanged(reassignment ? Type.REASSIGNED : Type.ASSIGNED, ticket, agent.getId(), previous);
        return response(reassignment);
    }

    private SingleResponse response(boolean reassignment) {
        return SingleResponse.builder().message(reassignment ? "Ticket reassigned" : "Ticket assigned").build();
    }

    @Transactional(readOnly = true)
    public PageResponse<AgentAssignedTaskResponse> getAssignedTasks(Users agent, TicketStatus status,
            int page, int size, String sort, String direction) {
        var pageable = Paging.request(page, size, sort, direction,
                Set.of("id", "createdAt", "updatedAt", "ticket.ticketNo", "ticket.updatedAt"));
        return Paging.response(assignments.findAccessibleAssignments(agent, status, pageable).map(mapper::assignedTaskResponse));
    }
}

package com.atharva.frontline.service;

import com.atharva.frontline.dto.request.OpenTicketRequest;
import com.atharva.frontline.dto.request.TicketStatusRequest;
import com.atharva.frontline.dto.request.TicketUpdateRequest;
import com.atharva.frontline.dto.response.*;
import com.atharva.frontline.entity.Customer;
import com.atharva.frontline.entity.Ticket;
import com.atharva.frontline.entity.TicketAssignment;
import com.atharva.frontline.entity.TicketTransition;
import com.atharva.frontline.entity.Users;
import com.atharva.frontline.enums.*;
import com.atharva.frontline.events.TicketChangedEvent.Type;
import com.atharva.frontline.exception.ForbiddenException;
import com.atharva.frontline.exception.InvalidRequestException;
import com.atharva.frontline.exception.NotFoundException;
import com.atharva.frontline.exception.TicketConflictException;
import com.atharva.frontline.mapper.TicketMapper;
import com.atharva.frontline.repository.CustomerRepository;
import com.atharva.frontline.repository.TicketAssignmentRepository;
import com.atharva.frontline.repository.TicketRepository;
import com.atharva.frontline.repository.TicketTransitionRepository;
import com.atharva.frontline.security.AccountType;
import com.atharva.frontline.security.BearerAuthenticator;
import com.atharva.frontline.security.TicketAccess;
import com.atharva.frontline.util.Paging;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.atharva.frontline.constants.ExceptionConstants.NOT_FOUND;
import static com.atharva.frontline.constants.TicketConstants.*;

@Service
@RequiredArgsConstructor
public class TicketService {
    private static final Set<String> SORT_FIELDS = Set.of(
            "id", "createdAt", "updatedAt", "subject", "ticketNo", "ticketStatus", "resolvedAt", "closedAt");

    private final TicketRepository tickets;
    private final TicketAssignmentRepository assignments;
    private final CustomerRepository customers;
    private final TicketTransitionRepository transitions;
    private final TicketMapper mapper;
    private final NotificationService notifications;
    private final TicketAccess access;
    private final BearerAuthenticator accounts;

    @Transactional
    public TicketOpenedResponse openTicket(OpenTicketRequest request, Customer customer, String key) {
        if (key != null && !key.matches("[A-Za-z0-9._:-]{1,128}")) {
            throw new InvalidRequestException("Invalid Idempotency-Key");
        }

        TicketCategory category = request.getCategory() == null ? TicketCategory.GENERAL : request.getCategory();
        if (key != null) {
            customers.lockById(customer.getId()).orElseThrow(() -> new NotFoundException("Customer not found"));
            Ticket existing = tickets.findByCustomer_IdAndIdempotencyKey(customer.getId(), key).orElse(null);
            if (existing != null) {
                if (!Objects.equals(existing.getSubject(), request.getSubject())
                        || !Objects.equals(existing.getDescription(), request.getDescription())
                        || existing.getCategory() != category) {
                    throw new TicketConflictException("Idempotency key already used for different ticket details");
                }
                return new TicketOpenedResponse(TICKET_OPENED, existing.getTicketNo());
            }
        }

        Ticket ticket = tickets.save(Ticket.builder().subject(request.getSubject()).description(request.getDescription())
                .customer(customer).priority(Priority.LOW).category(category).ticketStatus(TicketStatus.OPEN)
                .ticketNo(UUID.randomUUID().toString().toUpperCase(Locale.ROOT)).idempotencyKey(key).build());
        saveTransition(ticket, null, customer, null);
        notifications.ticketChanged(Type.CREATED, ticket, null, null);
        return new TicketOpenedResponse(TICKET_OPENED, ticket.getTicketNo());
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public TicketResponse getTicketDetails(UserDetails actor, String ticketNo) {
        Ticket ticket = requireTicketParticipant(ticketNo, actor);
        return mapper.ticketResponse(ticket, currentAssignment(ticket), actor instanceof Users);
    }

    public Ticket requireTicketParticipant(String ticketNo, UserDetails actor) {
        Ticket ticket = tickets.findByTicketNo(ticketNo).orElseThrow(() -> new NotFoundException(TICKET + NOT_FOUND));
        access.requireParticipant(ticket, actor);
        return ticket;
    }

    @Transactional(readOnly = true)
    public PageResponse<AllTicketResponse> getAllTicket(Customer customer, TicketStatus status, int page, int size,
                                                       String sort, String direction) {
        Pageable pageable = Paging.request(page, size, sort, direction, SORT_FIELDS);
        Page<Ticket> results = status == null
                ? tickets.findByCustomer_Id(customer.getId(), pageable)
                : tickets.findByCustomer_IdAndTicketStatus(customer.getId(), status, pageable);
        return Paging.response(results.map(mapper::allTicketResponses));
    }

    @Transactional(readOnly = true)
    public PageResponse<ManagerTicketResponse> managerQueue(Users actor, TicketStatus status, Priority priority,
            TicketCategory category, String query, Long agentId, boolean unassigned, boolean assigned, int page, int size,
            String sort, String direction) {
        access.requireManager(actor);
        if ((query != null && query.length() > 255) || (agentId != null && (agentId < 1 || unassigned))
                || (assigned && unassigned)) {
            throw new InvalidRequestException("Invalid search or assignee filters");
        }
        Pageable pageable = Paging.request(page, size, sort, direction, SORT_FIELDS);
        Page<Ticket> found = tickets.findAll(queueFilters(status, priority, category, query, agentId, unassigned, assigned), pageable);
        var current = assignments.findByTicket_IdInAndIsCurrentAgentTrue(found.map(Ticket::getId).getContent())
                .stream().collect(Collectors.toMap(assignment -> assignment.getTicket().getId(), Function.identity()));
        return Paging.response(found.map(ticket -> mapper.managerTicket(ticket, current.get(ticket.getId()))));
    }

    private Specification<Ticket> queueFilters(TicketStatus status, Priority priority, TicketCategory category,
                                               String query, Long agentId, boolean unassigned, boolean assigned) {
        return (root, criteria, builder) -> {
            List<Predicate> conditions = new ArrayList<>();
            if (status != null) {
                conditions.add(builder.equal(root.get("ticketStatus"), status));
            }
            if (priority != null) {
                conditions.add(builder.equal(root.get("priority"), priority));
            }
            if (category != null) {
                conditions.add(builder.equal(root.get("category"), category));
            }
            if (query != null && !query.isBlank()) {
                String pattern = "%" + query.strip().toLowerCase(Locale.ROOT)
                        .replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
                conditions.add(builder.or(builder.like(builder.lower(root.get("subject")), pattern, '!'),
                        builder.like(builder.lower(root.get("ticketNo")), pattern, '!')));
            }
            if (agentId != null || unassigned || assigned) {
                var current = criteria.subquery(Integer.class);
                var assignment = current.from(TicketAssignment.class);
                current.select(builder.literal(1)).where(builder.equal(assignment.get("ticket"), root),
                        builder.isTrue(assignment.get("isCurrentAgent")));
                if (agentId != null) {
                    current.where(current.getRestriction(), builder.equal(assignment.get("agent").get("id"), agentId));
                }
                conditions.add(unassigned ? builder.not(builder.exists(current)) : builder.exists(current));
            }
            return builder.and(conditions.toArray(Predicate[]::new));
        };
    }

    @Transactional
    public SingleResponse setPriority(TicketUpdateRequest request, Users actor) {
        access.requireManager(actor);
        Ticket ticket = lockTicket(request.getTicketNo());
        if (ticket.getPriority() != request.getPriority()) {
            ticket.setPriority(request.getPriority());
            notifications.ticketChanged(Type.PRIORITY_CHANGED, ticket, currentAgentId(ticket), null);
        }
        return SingleResponse.builder().message(TICKET_UPDATED).build();
    }

    @Transactional
    public TicketResponse changeStatus(String ticketNo, TicketStatusRequest request, UserDetails actor) {
        Ticket ticket = lockTicket(ticketNo);
        access.requireParticipant(ticket, actor);
        TicketStatus target = request.status();
        boolean customerAction = target == TicketStatus.CLOSED || target == TicketStatus.RE_OPENED;
        if (!(customerAction ? actor instanceof Customer || access.isManagerActor(actor) : actor instanceof Users)) {
            throw new ForbiddenException("This role cannot change the ticket to " + target);
        }

        String comment = request.resolutionComment() == null ? null : request.resolutionComment().strip();
        if (target == TicketStatus.RESOLVED && (comment == null || comment.isBlank())) {
            throw new InvalidRequestException("A resolution comment is required");
        }
        if (target != TicketStatus.RESOLVED && comment != null) {
            throw new InvalidRequestException("Resolution comments apply only when resolving a ticket");
        }
        TicketAssignment assignment = currentAssignment(ticket);
        TicketStatus current = ticket.getTicketStatus();
        if (current == target && (target != TicketStatus.RESOLVED || Objects.equals(ticket.getResolutionComment(), comment))) {
            return mapper.ticketResponse(ticket, assignment, actor instanceof Users);
        }
        if (current != request.expectedStatus() || !canChange(current, target)) {
            throw new TicketConflictException("Cannot change ticket from " + current + " to " + target);
        }
        if ((target == TicketStatus.RESOLVED || target == TicketStatus.IN_PROGRESS) && assignment == null) {
            throw new TicketConflictException("Assign an agent before progressing or resolving the ticket");
        }

        if (target == TicketStatus.RESOLVED) {
            ticket.setResolutionComment(comment);
            ticket.setResolvedAt(LocalDateTime.now());
            assignment.setTicketAssignmentStatus(TicketAssignmentStatus.RESOLVED);
        } else if (target == TicketStatus.CLOSED) {
            ticket.setClosedAt(LocalDateTime.now());
        } else if (target == TicketStatus.RE_OPENED) {
            ticket.setResolutionComment(null);
            ticket.setResolvedAt(null);
            ticket.setClosedAt(null);
            if (assignment != null) {
                assignment.setTicketAssignmentStatus(TicketAssignmentStatus.ACTIVE);
            }
        }
        recordStatus(ticket, target, actor, comment);
        tickets.flush();
        notifications.ticketChanged(Type.STATUS_CHANGED, ticket, agentId(assignment), null);
        return mapper.ticketResponse(ticket, assignment, actor instanceof Users);
    }

    private boolean canChange(TicketStatus from, TicketStatus to) {
        return switch (from) {
            case ASSIGNED, RE_OPENED -> to == TicketStatus.IN_PROGRESS || to == TicketStatus.RESOLVED;
            case IN_PROGRESS -> to == TicketStatus.RESOLVED;
            case RESOLVED -> to == TicketStatus.CLOSED || to == TicketStatus.RE_OPENED;
            case CLOSED -> to == TicketStatus.RE_OPENED;
            case OPEN -> false;
        };
    }

    void recordStatus(Ticket ticket, TicketStatus status, UserDetails actor, String comment) {
        TicketStatus previous = ticket.getTicketStatus();
        ticket.setTicketStatus(status);
        saveTransition(ticket, previous, actor, comment);
    }

    private void saveTransition(Ticket ticket, TicketStatus previous, UserDetails actor, String comment) {
        transitions.save(TicketTransition.builder().ticket(ticket).fromStatus(previous).status(ticket.getTicketStatus())
                .resolutionComment(comment).staff(actor instanceof Users staff ? staff : null)
                .customer(actor instanceof Customer customer ? customer : null).build());
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public PageResponse<TicketHistoryResponse> history(String ticketNo, UserDetails actor, int page, int size) {
        Ticket ticket = requireTicketParticipant(ticketNo, actor);
        Pageable pageable = Paging.request(page, size, "id", "asc", Set.of("id"));
        return Paging.response(transitions.findByTicket_Id(ticket.getId(), pageable).map(transition ->
                new TicketHistoryResponse(transition.getFromStatus(), transition.getStatus(),
                        transition.getResolutionComment(), transition.getCreatedAt())));
    }

    @Transactional(readOnly = true)
    public List<AllTicketResponse> getCustomerHistory(String ticketNo, Users actor) {
        Users currentActor = (Users) accounts.activeAccount(AccountType.EMPLOYEE, actor.getUsername());
        Ticket ticket = requireTicketParticipant(ticketNo, currentActor);
        if (ticket.getCustomer() == null) {
            return List.of();
        }
        Long customerId = ticket.getCustomer().getId();
        Pageable latest = PageRequest.of(0, 5, Sort.by("id").descending());
        List<Ticket> results = currentActor.getRole() == RoleType.AGENT
                ? tickets.findAccessibleCustomerHistory(customerId, currentActor.getId(), latest)
                : tickets.findByCustomer_Id(customerId, latest).getContent();
        return results.stream().map(mapper::allTicketResponses).toList();
    }

    Ticket lockTicket(String ticketNo) {
        return tickets.lockByTicketNo(ticketNo).orElseThrow(() -> new NotFoundException(TICKET + NOT_FOUND));
    }

    TicketAssignment currentAssignment(Ticket ticket) {
        List<TicketAssignment> current = assignments.findAllByTicket_IdAndIsCurrentAgentTrue(ticket.getId());
        return current.size() == 1 ? current.getFirst() : null;
    }

    Long currentAgentId(Ticket ticket) {
        return agentId(currentAssignment(ticket));
    }

    private Long agentId(TicketAssignment assignment) {
        return assignment == null || assignment.getAgent() == null ? null : assignment.getAgent().getId();
    }
}

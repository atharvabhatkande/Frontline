package com.atharva.frontline.security;

import com.atharva.frontline.entity.Customer;
import com.atharva.frontline.entity.Ticket;
import com.atharva.frontline.entity.TicketAssignment;
import com.atharva.frontline.entity.Users;
import com.atharva.frontline.enums.RoleType;
import com.atharva.frontline.exception.ForbiddenException;
import com.atharva.frontline.exception.NotFoundException;
import com.atharva.frontline.repository.TicketAssignmentRepository;
import com.atharva.frontline.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

import static com.atharva.frontline.constants.ExceptionConstants.NOT_FOUND;
import static com.atharva.frontline.constants.TicketConstants.TICKET;

@Component
@RequiredArgsConstructor
public class TicketAccess {
    private final TicketAssignmentRepository assignments;
    private final TicketRepository tickets;

    @Transactional(readOnly = true, propagation = Propagation.REQUIRES_NEW)
    public boolean canReadConversation(String ticketNo, UserDetails actor) {
        try {
            Ticket ticket = tickets.findByTicketNo(ticketNo).orElseThrow(() -> new NotFoundException(TICKET + NOT_FOUND));
            requireParticipant(ticket, actor);
            return true;
        } catch (NotFoundException e) {
            return false;
        }
    }

    public void requireParticipant(Ticket ticket, UserDetails actor) {
        if (actor instanceof Customer customer && customer.isEnabled()
                && AccountType.CUSTOMER.accepts(customer.getRole())
                && ticket.getCustomer() != null
                && Objects.equals(customer.getId(), ticket.getCustomer().getId())) {
            return;
        }
        if (actor instanceof Users staff && staff.isEnabled()) {
            if (isManager(staff)) {
                return;
            }
            if (staff.getRole() == RoleType.AGENT) {
                List<TicketAssignment> current = assignments.findAllByTicket_IdAndIsCurrentAgentTrue(ticket.getId());
                if (current.size() == 1 && Objects.equals(current.getFirst().getAgent().getId(), staff.getId())) {
                    return;
                }
            }
        }
        throw new NotFoundException(TICKET + NOT_FOUND);
    }

    public void requireManager(Users actor) {
        if (!isManager(actor)) {
            throw new ForbiddenException("Manager access required");
        }
    }

    public boolean isManagerActor(UserDetails actor) {
        return actor instanceof Users staff && isManager(staff);
    }

    private boolean isManager(Users actor) {
        return actor != null && actor.isEnabled()
                && (actor.getRole() == RoleType.MANAGER || actor.getRole() == RoleType.SUPER_ADMIN);
    }
}

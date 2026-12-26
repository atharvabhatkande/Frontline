package com.atharva.frontline.repository;

import com.atharva.frontline.entity.TicketAssignment;
import com.atharva.frontline.entity.Users;
import com.atharva.frontline.enums.TicketStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Collection;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

@Repository
public interface TicketAssignmentRepository extends JpaRepository<TicketAssignment,Long> {

    List<TicketAssignment> findAllByTicket_IdAndIsCurrentAgentTrue(Long ticketId);

    @EntityGraph(attributePaths = "agent")
    List<TicketAssignment> findByTicket_IdInAndIsCurrentAgentTrue(Collection<Long> ticketIds);

    @EntityGraph(attributePaths = {"agent", "ticket"})
    List<TicketAssignment> findByAgent_IdInAndIsCurrentAgentTrue(Collection<Long> agentIds);

    @EntityGraph(attributePaths = "ticket")

    @Query("""
            select a from TicketAssignment a
            where a.agent = :agent and a.isCurrentAgent = true and (:status is null or a.ticket.ticketStatus = :status)
              and (select count(currentAssignment) from TicketAssignment currentAssignment
                   where currentAssignment.ticket = a.ticket and currentAssignment.isCurrentAgent = true) = 1
            """)
    Page<TicketAssignment> findAccessibleAssignments(@Param("agent") Users agent,
            @Param("status") TicketStatus status, Pageable pageable);
}

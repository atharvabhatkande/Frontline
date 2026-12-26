package com.atharva.frontline.repository;

import com.atharva.frontline.entity.Ticket;

import com.atharva.frontline.enums.TicketStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TicketRepository extends JpaRepository<Ticket,Long>, JpaSpecificationExecutor<Ticket> {
    Optional<Ticket> findByCustomer_IdAndIdempotencyKey(Long customerId, String idempotencyKey);

    Optional<Ticket> findByTicketNo(String ticketNo);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Ticket t where t.ticketNo = :ticketNo")
    Optional<Ticket> lockByTicketNo(@Param("ticketNo") String ticketNo);

    Page<Ticket> findByCustomer_IdAndTicketStatus(Long id, TicketStatus ticketStatus, Pageable pageable);

    Page<Ticket> findByCustomer_Id(Long id, Pageable pageable);

    @Query("""
            select t from Ticket t
            where t.customer.id = :customerId
              and (select count(a) from TicketAssignment a where a.ticket = t and a.isCurrentAgent = true) = 1
              and exists (select a from TicketAssignment a
                          where a.ticket = t and a.isCurrentAgent = true and a.agent.id = :agentId)
            """)
    List<Ticket> findAccessibleCustomerHistory(@Param("customerId") Long customerId,
                                               @Param("agentId") Long agentId, Pageable pageable);
}

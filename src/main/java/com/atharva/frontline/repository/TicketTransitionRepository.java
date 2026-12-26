package com.atharva.frontline.repository;

import com.atharva.frontline.entity.TicketTransition;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketTransitionRepository extends JpaRepository<TicketTransition, Long> {
    Page<TicketTransition> findByTicket_Id(Long ticketId, Pageable pageable);
}

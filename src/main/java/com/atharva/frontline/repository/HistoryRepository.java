package com.atharva.frontline.repository;

import com.atharva.frontline.entity.History;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HistoryRepository extends JpaRepository<History, Long> {
    @EntityGraph(attributePaths = {"agent", "customer"})
    List<History> findByChat_IdAndIdGreaterThanOrderByIdAsc(Long chatId, long afterId, Pageable pageable);

    Optional<History> findByChat_IdAndCustomer_IdAndClientMessageId(Long chatId, Long customerId, UUID clientMessageId);

    Optional<History> findByChat_IdAndAgent_IdAndClientMessageId(Long chatId, Long agentId, UUID clientMessageId);

    Optional<History> findByIdAndChat_Ticket_Id(Long id, Long ticketId);
}

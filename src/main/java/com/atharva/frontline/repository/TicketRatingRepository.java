package com.atharva.frontline.repository;

import com.atharva.frontline.entity.CustomerFeedBack;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface TicketRatingRepository extends JpaRepository<CustomerFeedBack,Long> {
    boolean existsByTicket_Id(Long ticketId);
    Optional<CustomerFeedBack> findFirstByTicket_IdOrderByIdDesc(Long ticketId);
}

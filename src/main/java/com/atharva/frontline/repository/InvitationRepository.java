package com.atharva.frontline.repository;

import com.atharva.frontline.entity.Invitation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvitationRepository extends JpaRepository<Invitation, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Invitation> findByUsernameAndCode(String username, String code);

    Page<Invitation> findByExpireAtAfter(Instant now, Pageable pageable);

    Page<Invitation> findByInvitedBy_IdAndExpireAtAfter(Long issuer, Instant now, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select invitation from Invitation invitation where invitation.id = :id")
    Optional<Invitation> lockById(@Param("id") Long id);
}

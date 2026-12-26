package com.atharva.frontline.repository;

import com.atharva.frontline.entity.RefreshToken;
import com.atharva.frontline.security.AccountType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshToken> findByTokenAndAccountType(String token, AccountType accountType);
}

package com.atharva.frontline.repository;

import com.atharva.frontline.entity.Users;
import com.atharva.frontline.enums.RoleType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CustomUsersRepository extends JpaRepository<Users,Long> {
    Optional<Users> findByUsername(String username);

    Page<Users> findByRoleAndIsEnabledTrue(RoleType roleType, Pageable pageable);

    Page<Users> findByRoleIn(java.util.Set<RoleType> roles, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Users u where u.id = :id")
    Optional<Users> lockById(@Param("id") Long id);
}

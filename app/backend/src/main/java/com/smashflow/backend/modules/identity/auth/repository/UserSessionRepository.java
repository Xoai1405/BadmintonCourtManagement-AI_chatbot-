package com.smashflow.backend.modules.identity.auth.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.smashflow.backend.modules.identity.auth.model.UserSession;
import com.smashflow.backend.modules.identity.auth.model.enums.SessionStatus;

import jakarta.persistence.LockModeType;

public interface UserSessionRepository extends JpaRepository<UserSession, Long> {

        List<UserSession> findByUser_IdAndStatus(
                        Long userId,
                        SessionStatus status);

        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("SELECT s FROM UserSession s WHERE s.id = :id")
        Optional<UserSession> findByIdForUpdate(@Param("id") Long id);

}
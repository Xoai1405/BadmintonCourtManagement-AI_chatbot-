
package com.smashflow.backend.modules.identity.auth.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;

import com.smashflow.backend.modules.identity.auth.model.RefreshToken;
import com.smashflow.backend.modules.identity.auth.model.enums.RefreshTokenStatus;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository
        extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    List<RefreshToken> findBySession_IdAndStatus(
            Long sessionId,
            RefreshTokenStatus status);

    @Query("""
                SELECT rt.session.id
                FROM RefreshToken rt
                WHERE rt.tokenHash = :tokenHash
            """)
    Optional<Long> findSessionIdByTokenHash(
            @Param("tokenHash") String tokenHash);
}

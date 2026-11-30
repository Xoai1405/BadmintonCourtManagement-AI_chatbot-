
package com.smashflow.backend.modules.identity.auth.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.smashflow.backend.modules.identity.auth.model.RefreshToken;
import com.smashflow.backend.modules.identity.auth.model.enums.RefreshTokenStatus;

public interface RefreshTokenRepository
        extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    List<RefreshToken> findBySession_IdAndStatus(
            Long sessionId,
            RefreshTokenStatus status);
}

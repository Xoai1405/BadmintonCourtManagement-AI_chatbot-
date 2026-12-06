
package com.smashflow.backend.modules.identity.auth.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import com.smashflow.backend.modules.identity.auth.exception.InvalidRefreshTokenException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smashflow.backend.modules.identity.auth.model.RefreshToken;
import com.smashflow.backend.modules.identity.auth.model.UserSession;
import com.smashflow.backend.modules.identity.auth.model.enums.RefreshTokenStatus;
import com.smashflow.backend.modules.identity.auth.model.enums.SessionStatus;
import com.smashflow.backend.modules.identity.auth.repository.RefreshTokenRepository;
import com.smashflow.backend.modules.identity.auth.repository.UserSessionRepository;
import com.smashflow.backend.modules.identity.auth.security.RefreshTokenCrypto;
import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.modules.identity.user.model.enums.UserStatus;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserSessionService {

        private static final int IDLE_TIMEOUT_DAYS = 7;
        private static final int ABSOLUTE_TIMEOUT_DAYS = 30;

        private final UserSessionRepository userSessionRepository;
        private final RefreshTokenRepository refreshTokenRepository;
        private final RefreshTokenCrypto refreshTokenCrypto;

        @Transactional
        public SessionCreationResult createSession(User user) {

                // 1. Validate input
                if (user == null || user.getId() == null) {
                        throw new IllegalArgumentException(
                                        "User must be persisted before creating a session");
                }

                // 2. Calculate expiration timestamps using UTC
                LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

                // 3. Create UserSession
                UserSession session = new UserSession();
                session.setUser(user);
                session.setStatus(SessionStatus.ACTIVE);
                session.setCreatedAt(now);
                session.setIdleExpiresAt(
                                now.plusDays(IDLE_TIMEOUT_DAYS));
                session.setAbsoluteExpiresAt(
                                now.plusDays(ABSOLUTE_TIMEOUT_DAYS));

                // 4. Save Session
                UserSession savedSession = userSessionRepository.save(session);

                // 5. Generate raw Refresh Token
                String rawToken = refreshTokenCrypto.generateRawToken();

                // 6. Hash Refresh Token
                String tokenHash = refreshTokenCrypto.hashToken(rawToken);

                // 7. Create RefreshToken
                RefreshToken refreshToken = new RefreshToken();
                refreshToken.setSession(savedSession);
                refreshToken.setTokenHash(tokenHash);
                refreshToken.setStatus(RefreshTokenStatus.ACTIVE);
                refreshToken.setCreatedAt(now);

                // 8. Save RefreshToken
                refreshTokenRepository.save(refreshToken);

                // 9. Return raw token for setting HttpOnly Cookie
                return new SessionCreationResult(rawToken);
        }

        @Transactional
        public RefreshSessionResult refreshSession(String rawToken) {

                // 1. Validate input
                if (rawToken == null || rawToken.isBlank()) {
                        throw new InvalidRefreshTokenException(
                                        "Refresh token is missing");
                }

                // 2. Hash raw token
                String tokenHash = refreshTokenCrypto.hashToken(rawToken);

                // 3. Find Session ID without loading RefreshToken Entity
                Long sessionId = refreshTokenRepository
                                .findSessionIdByTokenHash(tokenHash)
                                .orElseThrow(() -> new InvalidRefreshTokenException(
                                                "Refresh token is invalid"));

                // 4. Lock Session row
                UserSession session = userSessionRepository
                                .findByIdForUpdate(sessionId)
                                .orElseThrow(() -> new InvalidRefreshTokenException(
                                                "Session not found"));

                LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

                // 5. Check Session status
                if (session.getStatus() == SessionStatus.REVOKED) {
                        return new RefreshSessionResult(
                                        RefreshSessionStatus.INVALID, null, null);
                }

                if (session.getStatus() == SessionStatus.EXPIRED) {
                        return new RefreshSessionResult(
                                        RefreshSessionStatus.SESSION_EXPIRED, null, null);
                }

                // 6. Check Session expiration
                boolean idleExpired = !now.isBefore(session.getIdleExpiresAt());

                boolean absoluteExpired = !now.isBefore(session.getAbsoluteExpiresAt());

                if (idleExpired || absoluteExpired) {

                        session.setStatus(SessionStatus.EXPIRED);

                        return new RefreshSessionResult(
                                        RefreshSessionStatus.SESSION_EXPIRED, null, null);
                }

                // 7. Re-read RefreshToken after acquiring Session lock
                RefreshToken currentToken = refreshTokenRepository
                                .findByTokenHash(tokenHash)
                                .orElseThrow(() -> new InvalidRefreshTokenException(
                                                "Refresh token is invalid"));

                // 8. Handle token status
                if (currentToken.getStatus() == RefreshTokenStatus.USED) {

                        // Reuse Detection: revoke entire Session
                        session.setStatus(SessionStatus.REVOKED);
                        session.setRevokedAt(now);

                        // Revoke only ACTIVE tokens
                        List<RefreshToken> activeTokens = refreshTokenRepository.findBySession_IdAndStatus(
                                        sessionId,
                                        RefreshTokenStatus.ACTIVE);

                        activeTokens.forEach(token -> token.setStatus(RefreshTokenStatus.REVOKED));

                        return new RefreshSessionResult(
                                        RefreshSessionStatus.REUSE_DETECTED, null, null);
                }

                if (currentToken.getStatus() == RefreshTokenStatus.REVOKED) {
                        return new RefreshSessionResult(
                                        RefreshSessionStatus.INVALID, null, null);
                }

                User user = session.getUser();

                if (user.getStatus() != UserStatus.ACTIVE) {

                        session.setStatus(SessionStatus.REVOKED);
                        session.setRevokedAt(now);

                        List<RefreshToken> activeTokens = refreshTokenRepository.findBySession_IdAndStatus(
                                        sessionId,
                                        RefreshTokenStatus.ACTIVE);

                        activeTokens.forEach(token -> token.setStatus(RefreshTokenStatus.REVOKED));

                        return new RefreshSessionResult(
                                        RefreshSessionStatus.ACCOUNT_INACTIVE,
                                        null,
                                        null);
                }

                // 9. Rotation: ACTIVE -> USED
                currentToken.setStatus(RefreshTokenStatus.USED);
                currentToken.setUsedAt(now);

                // Extend Idle Timeout, but never exceed Absolute Timeout
                LocalDateTime newIdleExpiresAt = now.plusDays(IDLE_TIMEOUT_DAYS);

                if (newIdleExpiresAt.isAfter(session.getAbsoluteExpiresAt())) {
                        newIdleExpiresAt = session.getAbsoluteExpiresAt();
                }

                session.setIdleExpiresAt(newIdleExpiresAt);

                // Flush old token UPDATE before inserting new ACTIVE token
                refreshTokenRepository.flush();

                // 10. Generate replacement Refresh Token
                String newRawToken = refreshTokenCrypto.generateRawToken();

                String newTokenHash = refreshTokenCrypto.hashToken(newRawToken);

                RefreshToken newToken = new RefreshToken();
                newToken.setSession(session);
                newToken.setTokenHash(newTokenHash);
                newToken.setStatus(RefreshTokenStatus.ACTIVE);
                newToken.setCreatedAt(now);

                refreshTokenRepository.save(newToken);

                // 11. Return result
                return new RefreshSessionResult(
                                RefreshSessionStatus.ROTATED,
                                newRawToken,
                                session.getUser().getId());
        }

        @Transactional
        public void revokeSession(String rawToken) {

                // 1. Missing token: nothing to revoke
                if (rawToken == null || rawToken.isBlank()) {
                        return;
                }

                // 2. Hash raw token
                String tokenHash = refreshTokenCrypto.hashToken(rawToken);

                // 3. Find the associated Session ID
                Long sessionId = refreshTokenRepository
                                .findSessionIdByTokenHash(tokenHash)
                                .orElse(null);

                // Token not found: logout remains successful
                if (sessionId == null) {
                        return;
                }

                // 4. Lock the Session to prevent concurrent Refresh
                UserSession session = userSessionRepository
                                .findByIdForUpdate(sessionId)
                                .orElse(null);

                if (session == null) {
                        return;
                }

                // 5. Preserve EXPIRED as a distinct state
                if (session.getStatus() == SessionStatus.EXPIRED) {
                        return;
                }

                // 6. Revoke the Session
                if (session.getStatus() != SessionStatus.REVOKED) {
                        session.setStatus(SessionStatus.REVOKED);
                        session.setRevokedAt(LocalDateTime.now(ZoneOffset.UTC));
                }

                // 7. Revoke remaining ACTIVE Refresh Tokens
                List<RefreshToken> activeTokens = refreshTokenRepository.findBySession_IdAndStatus(
                                sessionId,
                                RefreshTokenStatus.ACTIVE);

                activeTokens.forEach(token -> token.setStatus(RefreshTokenStatus.REVOKED));
        }

        @Transactional
        public void revokeAllSessions(User user) {
                // Validate input
                if (user == null || user.getId() == null) {
                        throw new IllegalArgumentException(
                                        "Người dùng không tồn tại");
                }

                List<UserSession> sessions = userSessionRepository.findByUser_IdAndStatus(user.getId(),
                                SessionStatus.ACTIVE);

                // revork each session
                for (UserSession x : sessions) {
                        if (x.getId() == null)
                                continue;
                        if (x.getStatus() == SessionStatus.EXPIRED)
                                continue;
                        if (x.getStatus() != SessionStatus.REVOKED) {
                                x.setStatus(SessionStatus.REVOKED);
                                x.setRevokedAt(LocalDateTime.now(ZoneOffset.UTC));
                        }
                        // Revoke remaining ACTIVE Refresh Tokens
                        List<RefreshToken> activeTokens = refreshTokenRepository.findBySession_IdAndStatus(
                                        x.getId(),
                                        RefreshTokenStatus.ACTIVE);

                        activeTokens.forEach(token -> token.setStatus(RefreshTokenStatus.REVOKED));
                }
        }

}

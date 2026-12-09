package com.smashflow.backend.modules.identity.auth.service;

import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.time.LocalDateTime;
import java.time.ZoneId;

import com.smashflow.backend.modules.identity.user.model.User;

@Service
public class JwtService {
    @Value("${app.jwt.secret}")
    private String secret;

    @Value("${app.jwt.expiration-ms}")
    private long expirationMs;

    private SecretKey getSigningKey() {
        byte[] keyBytes = Decoders.BASE64.decode(secret);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    // Tạo token
    public String generateToken(String emailOrPhoneNumber) {
        return buildToken(emailOrPhoneNumber, null);
    }

    public String generateToken(User user) {
        return buildToken(user.getEmail(), user.getId());
    }

    private String buildToken(String subject, Long userId) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + expirationMs);

        var builder = Jwts.builder()
                .subject(subject)
                .issuedAt(now)
                .expiration(expiry);

        if (userId != null) {
            builder.claim("uid", userId);
        }

        return builder
                .signWith(getSigningKey())
                .compact();
    }

    // Đọc token
    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public String extractEmailOrPhoneNumber(String token) {
        return parseClaims(token).getSubject();
    }

    public Long extractUserId(String token) {
        Object raw = parseClaims(token).get("uid");
        return raw instanceof Number number ? number.longValue() : null;
    }

    public LocalDateTime extractIssuedAt(String token) {
        Date issuedAt = parseClaims(token).getIssuedAt();
        return LocalDateTime.ofInstant(issuedAt.toInstant(), ZoneId.systemDefault());
    }
}

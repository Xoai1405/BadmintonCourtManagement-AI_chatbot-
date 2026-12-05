package com.smashflow.backend.modules.identity.auth.service;

public record RefreshSessionResult(
        RefreshSessionStatus status,
        String rawRefreshToken,
        Long userId) {
}
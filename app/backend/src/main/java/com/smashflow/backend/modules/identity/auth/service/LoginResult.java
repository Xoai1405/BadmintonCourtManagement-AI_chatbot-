package com.smashflow.backend.modules.identity.auth.service;

import com.smashflow.backend.modules.identity.auth.dto.response.LoginResponse;

public record LoginResult(
        LoginResponse loginResponse,
        String rawRefreshToken) {
}
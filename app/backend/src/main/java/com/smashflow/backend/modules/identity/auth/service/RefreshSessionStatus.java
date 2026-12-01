package com.smashflow.backend.modules.identity.auth.service;

public enum RefreshSessionStatus {
    ROTATED,
    REUSE_DETECTED,
    SESSION_EXPIRED,
    ACCOUNT_INACTIVE,
    INVALID
}
package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.smashflow.backend.modules.chatbot.service.GuestChatLimit;

/** UF30 – GuestChatLimit.reserve(String, String, Instant). Giới hạn: 2 lượt/phút, 3 lượt/ngày/session, 4 lượt/ngày/IP. */
class GuestChatQuotaTest {

    private static final String SESSION = "session-001";
    private static final String IP = "203.0.113.10";
    /** 17:00 giờ Việt Nam ngày 15/12/2026. */
    private static final Instant T0 = Instant.parse("2026-12-15T10:00:00Z");

    private final GuestChatLimit limit = new GuestChatLimit(2, 3, 4);

    @Test
    @DisplayName("UF30-UTCID01: Lượt đầu tiên trong ngày được chấp nhận")
    void reserve_firstRequest() {
        assertTrue(limit.reserve(SESSION, IP, T0));
    }

    @Test
    @DisplayName("UF30-UTCID02: Đủ 2 lượt trong 60 giây thì lượt thứ 3 bị từ chối")
    void reserve_minuteLimitReached() {
        assertTrue(limit.reserve(SESSION, IP, T0));
        assertTrue(limit.reserve(SESSION, IP, T0.plusSeconds(30)));

        assertFalse(limit.reserve(SESSION, IP, T0.plusSeconds(59)));
        // Lượt bị từ chối không làm tăng quota: phút sau vẫn còn lượt thứ 3 trong ngày
        assertTrue(limit.reserve(SESSION, IP, T0.plusSeconds(90)));
    }

    @Test
    @DisplayName("UF30-UTCID03: Session đã dùng hết 3 lượt trong ngày")
    void reserve_dailyLimitReached() {
        assertTrue(limit.reserve(SESSION, IP, T0));
        assertTrue(limit.reserve(SESSION, IP, T0.plusSeconds(61)));
        assertTrue(limit.reserve(SESSION, IP, T0.plusSeconds(122)));

        assertFalse(limit.reserve(SESSION, IP, T0.plusSeconds(183)));
    }

    @Test
    @DisplayName("UF30-UTCID04: Sang ngày mới theo giờ Việt Nam thì quota được làm mới")
    void reserve_resetsAtVietnamMidnight() {
        assertTrue(limit.reserve(SESSION, IP, T0));
        assertTrue(limit.reserve(SESSION, IP, T0.plusSeconds(61)));
        assertTrue(limit.reserve(SESSION, IP, T0.plusSeconds(122)));
        assertFalse(limit.reserve(SESSION, IP, Instant.parse("2026-12-15T16:59:59Z")));

        // 00:00 ngày 16/12/2026 giờ Việt Nam
        assertTrue(limit.reserve(SESSION, IP, Instant.parse("2026-12-15T17:00:00Z")));
    }
}

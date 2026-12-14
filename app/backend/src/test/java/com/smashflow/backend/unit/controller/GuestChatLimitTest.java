package com.smashflow.backend.unit.controller;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import com.smashflow.backend.modules.chatbot.service.GuestChatLimit;

class GuestChatLimitTest {
    @Test void rollingMinuteDailySessionAndSharedIp() {
        var limit = new GuestChatLimit(1, 2, 3);
        Instant now = Instant.parse("2030-01-01T16:00:00Z");
        assertTrue(limit.reserve("a", "ip", now));
        assertFalse(limit.reserve("a", "ip", now.plusSeconds(59)));
        assertTrue(limit.reserve("a", "ip", now.plusSeconds(60)));
        assertFalse(limit.reserve("a", "other", now.plusSeconds(120)));
        assertTrue(limit.reserve("b", "ip", now.plusSeconds(130)));
        assertFalse(limit.reserve("c", "ip", now.plusSeconds(140)));
        assertTrue(limit.reserve("a", "ip", now.plusSeconds(3600)));
    }
}

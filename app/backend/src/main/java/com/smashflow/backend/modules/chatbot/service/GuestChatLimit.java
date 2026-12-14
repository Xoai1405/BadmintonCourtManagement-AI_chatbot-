package com.smashflow.backend.modules.chatbot.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class GuestChatLimit {
    private final int minuteLimit, dailyLimit, ipLimit;
    private final Map<String, Usage> sessions = new HashMap<>();
    private final Map<String, Integer> addresses = new HashMap<>();
    private LocalDate day;

    private static final class Usage {
        final ArrayDeque<Instant> recent = new ArrayDeque<>();
        int total;
    }

    public GuestChatLimit(@Value("${chatbot.guest.minute:5}") int minute,
                          @Value("${chatbot.guest.daily:20}") int daily,
                          @Value("${chatbot.guest.ip-daily:100}") int ip) {
        minuteLimit = minute;
        dailyLimit = daily;
        ipLimit = ip;
    }

    public synchronized boolean reserve(String session, String ip, Instant now) {
        LocalDate today = now.atZone(ZoneId.of("Asia/Ho_Chi_Minh")).toLocalDate();
        if (!today.equals(day)) {
            sessions.clear();
            addresses.clear();
            day = today;
        }
        if (addresses.getOrDefault(ip, 0) >= ipLimit) return false;
        Usage usage = sessions.computeIfAbsent(session, ignored -> new Usage());
        Instant cutoff = now.minusSeconds(60);
        while (!usage.recent.isEmpty() && !usage.recent.peekFirst().isAfter(cutoff)) {
            usage.recent.removeFirst();
        }
        if (usage.total >= dailyLimit || usage.recent.size() >= minuteLimit) return false;
        usage.recent.addLast(now);
        usage.total++;
        addresses.merge(ip, 1, Integer::sum);
        return true;
    }
}

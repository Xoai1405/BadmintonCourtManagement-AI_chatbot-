package com.smashflow.backend.modules.chatbot.dto;

import java.util.List;
import java.util.Map;

public record BookingPreview(String status, List<String> missingFields, String message,
        Map<String, Object> details) {}

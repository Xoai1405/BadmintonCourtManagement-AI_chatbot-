package com.smashflow.backend.modules.chatbot.ai.dto;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Định nghĩa các function mà AI được phép sử dụng.
 *
 * Parameters sử dụng JSON Schema trung lập,
 * không phụ thuộc cấu trúc riêng của provider.
 */
public record ChatModelToolDefinition(

        String name,

        String description,

        Map<String, Object> parameters,

        boolean strict

) {

    public ChatModelToolDefinition {
        parameters = parameters == null
                ? Map.of()
                : Collections.unmodifiableMap(
                        new LinkedHashMap<>(parameters));
    }
}
package com.smashflow.backend.modules.chatbot.ai.dto;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Đại diện cho một Function Call do AI trả về.
 */
public record ChatModelToolCall(

        // ID của Function Call do provider cấp.
        String callId,

        // Tên function.
        String name,

        // Tham số function.
        Map<String, Object> arguments

) {

    public ChatModelToolCall {
        arguments = arguments == null
                ? Map.of()
                : Collections.unmodifiableMap(
                        new LinkedHashMap<>(arguments));
    }
}
package com.smashflow.backend.modules.chatbot.ai.dto;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record ChatModelInputItem(

        Type type,

        Role role,

        String content,

        String callId,

        String name,

        Map<String, Object> arguments,

        Map<String, Object> output

) {

    public enum Type {
        MESSAGE,
        TOOL_CALL,
        TOOL_RESULT
    }

    public enum Role {
        USER,
        ASSISTANT
    }

    public ChatModelInputItem {
        arguments = immutableMap(arguments);
        output = immutableMap(output);
    }

    /**
     * Tạo tin nhắn thông thường.
     */
    public static ChatModelInputItem message(
            Role role,
            String content) {
        return new ChatModelInputItem(
                Type.MESSAGE,
                role,
                content,
                null,
                null,
                null,
                null);
    }

    /**
     * Tạo một Function Call do AI yêu cầu.
     */
    public static ChatModelInputItem toolCall(
            String callId,
            String name,
            Map<String, Object> arguments) {
        return new ChatModelInputItem(
                Type.TOOL_CALL,
                Role.ASSISTANT,
                null,
                callId,
                name,
                arguments,
                null);
    }

    /**
     * Tạo kết quả Function sau khi backend thực thi.
     */
    public static ChatModelInputItem toolResult(
            String callId,
            String name,
            Map<String, Object> output) {
        return new ChatModelInputItem(
                Type.TOOL_RESULT,
                null,
                null,
                callId,
                name,
                null,
                output);
    }

    private static Map<String, Object> immutableMap(
            Map<String, Object> source) {
        if (source == null) {
            return Map.of();
        }

        return Collections.unmodifiableMap(
                new LinkedHashMap<>(source));
    }

}
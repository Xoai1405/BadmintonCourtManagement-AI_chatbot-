package com.smashflow.backend.modules.chatbot.ai.dto;

import java.util.List;

/**
 * Request trung lập gửi đến AI Provider.
 */
public record ChatModelRequest(

        // System Prompt + FAQ Knowledge.
        String instructions,

        // Lịch sử hội thoại và kết quả Function.
        List<ChatModelInputItem> input,

        // Các function AI được phép sử dụng.
        List<ChatModelToolDefinition> tools,

        // Giới hạn token đầu ra.
        Integer maxOutputTokens

) {

    public ChatModelRequest {
        input = input == null
                ? List.of()
                : List.copyOf(input);

        tools = tools == null
                ? List.of()
                : List.copyOf(tools);
    }
}
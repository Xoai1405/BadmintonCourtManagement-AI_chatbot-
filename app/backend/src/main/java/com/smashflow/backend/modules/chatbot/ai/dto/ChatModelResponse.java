package com.smashflow.backend.modules.chatbot.ai.dto;

import java.util.List;

/**
 * Response trung lập nhận từ AI Provider.
 */
public record ChatModelResponse(

        // Nội dung AI trả lời.
        String text,

        // Những Function Call AI yêu cầu.
        List<ChatModelToolCall> toolCalls,

        // Trạng thái hoàn thành.
        String status

) {

    public ChatModelResponse {
        toolCalls = toolCalls == null
                ? List.of()
                : List.copyOf(toolCalls);
    }

    public boolean hasToolCalls() {
        return !toolCalls.isEmpty();
    }
}
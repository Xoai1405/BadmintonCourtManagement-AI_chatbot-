
package com.smashflow.backend.modules.chatbot.ai.dto;

import java.util.List;

public record ChatModelResponse(

        String continuationToken,

        String text,

        List<ChatModelToolCall> toolCalls,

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

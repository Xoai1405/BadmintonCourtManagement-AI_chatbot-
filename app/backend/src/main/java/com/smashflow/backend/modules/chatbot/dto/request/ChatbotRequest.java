package com.smashflow.backend.modules.chatbot.dto.request;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatbotRequest(

        @NotBlank @Size(max = 2000) String message,

        @Size(max = 10) List<@Valid ChatHistoryMessage> history

) {
    public ChatbotRequest {
        history = history == null
                ? List.of()
                : List.copyOf(history);
    }
}
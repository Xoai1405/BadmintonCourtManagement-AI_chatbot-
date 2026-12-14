package com.smashflow.backend.modules.chatbot.dto.request;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatbotRequest(

        @NotBlank @Size(max = 2000) String message,

        @Size(max = 10) List<@Valid ChatHistoryMessage> history,
        @Valid com.smashflow.backend.modules.chatbot.dto.BookingDraft bookingDraft,
        @jakarta.validation.constraints.Pattern(regexp = "SELECT_COURT|CANCEL|SUPPORT") String action,
        Long courtId

) {
    public ChatbotRequest {
        history = history == null
                ? List.of()
                : List.copyOf(history);
    }
}

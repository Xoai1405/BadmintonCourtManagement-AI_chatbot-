
package com.smashflow.backend.modules.chatbot.dto.response;

import java.util.List;

public record ChatbotResponse(
                String reply,
                List<ChatbotCourtCardResponse> courts) {

        public ChatbotResponse {
                courts = courts == null
                                ? List.of()
                                : List.copyOf(courts);
        }

        // Constructor tương thích tạm thời
        // với ChatbotController hiện tại.
        public ChatbotResponse(String reply) {
                this(reply, List.of());
        }
}

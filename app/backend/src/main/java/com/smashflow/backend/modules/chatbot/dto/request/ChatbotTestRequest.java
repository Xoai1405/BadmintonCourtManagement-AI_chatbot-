
package com.smashflow.backend.modules.chatbot.dto.request;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatbotTestRequest(

        @NotBlank(message = "Tin nhắn không được để trống") @Size(max = 2000, message = "Tin nhắn không được vượt quá 2000 ký tự") String message,

        @Size(max = 20, message = "Chỉ hỗ trợ tối đa 20 tin nhắn lịch sử") List<@Valid ChatHistoryMessage> history

) {

    public ChatbotTestRequest {
        history = history == null ? List.of() : List.copyOf(history);
    }
}

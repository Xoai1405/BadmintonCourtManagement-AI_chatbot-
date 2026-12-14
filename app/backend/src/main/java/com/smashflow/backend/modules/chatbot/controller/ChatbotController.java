
package com.smashflow.backend.modules.chatbot.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.smashflow.backend.modules.chatbot.dto.request.ChatbotRequest;
import com.smashflow.backend.modules.chatbot.dto.response.ChatbotResponse;
import com.smashflow.backend.modules.chatbot.service.ChatbotService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/chatbot")
@RequiredArgsConstructor
public class ChatbotController {

    private final ChatbotService chatbotService;
    private final com.smashflow.backend.modules.chatbot.service.ChatbotSupportService supportService;
    @org.springframework.web.bind.annotation.GetMapping("/support")
    public com.smashflow.backend.modules.chatbot.dto.SupportHandoff support() { return supportService.get("CONTACT_INFO"); }

    /**
     * API chat chính thức dành cho khách hàng.
     */
    @PostMapping("/chat")
    public ChatbotResponse chat(
            @Valid @RequestBody ChatbotRequest request) {
        return chatbotService.chatWithTools(
                request.message(),
                request.history(), request.bookingDraft(), request.action(), request.courtId());
    }
}

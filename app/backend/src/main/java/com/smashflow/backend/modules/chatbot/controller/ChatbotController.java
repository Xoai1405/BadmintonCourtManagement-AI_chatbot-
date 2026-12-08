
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

    /**
     * API chat chính thức dành cho khách hàng.
     */
    @PostMapping("/chat")
    public ChatbotResponse chat(
            @Valid @RequestBody ChatbotRequest request) {

        String reply = chatbotService.chatWithTools(
                request.message(),
                request.history());

        return new ChatbotResponse(reply);
    }
}

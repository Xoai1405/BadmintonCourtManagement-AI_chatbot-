
package com.smashflow.backend.modules.chatbot.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.smashflow.backend.modules.chatbot.dto.request.ChatbotTestRequest;
import com.smashflow.backend.modules.chatbot.dto.response.ChatbotTestResponse;
import com.smashflow.backend.modules.chatbot.service.ChatbotTestService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/chatbot")
public class ChatbotTestController {

    private final ChatbotTestService chatbotTestService;

    public ChatbotTestController(
            ChatbotTestService chatbotTestService) {
        this.chatbotTestService = chatbotTestService;
    }

    @PostMapping("/test")
    public ResponseEntity<ChatbotTestResponse> testChat(
            @Valid @RequestBody ChatbotTestRequest request) {

        String reply = chatbotTestService.chat(
                request.message());

        return ResponseEntity.ok(
                new ChatbotTestResponse(reply));
    }
}

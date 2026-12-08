
package com.smashflow.backend.modules.chatbot.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.smashflow.backend.modules.chatbot.dto.request.ChatbotTestRequest;
import com.smashflow.backend.modules.chatbot.dto.response.ChatbotTestResponse;
import com.smashflow.backend.modules.chatbot.service.ChatbotService;
import com.smashflow.backend.modules.chatbot.dto.response.ChatbotToolTestResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/chatbot")
@RequiredArgsConstructor
public class ChatbotTestController {

    private final ChatbotService chatbotTestService;

    @PostMapping("/test")
    public ResponseEntity<ChatbotTestResponse> testChat(
            @Valid @RequestBody ChatbotTestRequest request) {

        String reply = chatbotTestService.chat(
                request.message(),
                request.history());

        return ResponseEntity.ok(
                new ChatbotTestResponse(reply));
    }

    @PostMapping("/tools/test")
    public ResponseEntity<ChatbotToolTestResponse> testFunctionCalling(
            @Valid @RequestBody ChatbotTestRequest request) {

        ChatbotToolTestResponse response = chatbotTestService.testFunctionCalling(
                request.message(),
                request.history());

        return ResponseEntity.ok(response);
    }

    @PostMapping("/tools/execute")
    public String executeTools(
            @Valid @RequestBody ChatbotTestRequest request) {
        return chatbotTestService.chatWithTools(
                request.message(),
                request.history());
    }

}


package com.smashflow.backend.modules.chatbot.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.smashflow.backend.modules.chatbot.dto.request.ChatbotTestRequest;
import com.smashflow.backend.modules.chatbot.dto.response.ChatbotResponse;
import com.smashflow.backend.modules.chatbot.dto.response.ChatbotTestResponse;
import com.smashflow.backend.modules.chatbot.dto.response.ChatbotToolTestResponse;
import com.smashflow.backend.modules.chatbot.service.ChatbotService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/chatbot")
@RequiredArgsConstructor
public class ChatbotTestController {

        private final ChatbotService chatbotService;

        /**
         * Test chat thông thường.
         */
        @PostMapping("/test")
        public ResponseEntity<ChatbotTestResponse> testChat(
                        @Valid @RequestBody ChatbotTestRequest request) {

                String reply = chatbotService.chat(
                                request.message(),
                                request.history());

                return ResponseEntity.ok(
                                new ChatbotTestResponse(reply));
        }

        /**
         * Test khả năng Gemini nhận diện Function Calling.
         * Chưa thực thi function ở backend.
         */
        @PostMapping("/tools/test")
        public ResponseEntity<ChatbotToolTestResponse> testFunctionCalling(
                        @Valid @RequestBody ChatbotTestRequest request) {

                ChatbotToolTestResponse response = chatbotService.testFunctionCalling(
                                request.message(),
                                request.history());

                return ResponseEntity.ok(response);
        }

        /**
         * Test luồng Function Calling hoàn chỉnh.
         * Backend thực thi function và gửi kết quả lại Gemini.
         *
         * Response bao gồm:
         * - reply: câu trả lời cuối cùng.
         * - courts: danh sách sân có thể hiển thị thành Court Cards.
         */
        @PostMapping("/tools/execute")
        public ResponseEntity<ChatbotResponse> executeTools(
                        @Valid @RequestBody ChatbotTestRequest request) {

                ChatbotResponse response = chatbotService.chatWithTools(
                                request.message(),
                                request.history());

                return ResponseEntity.ok(response);
        }
}

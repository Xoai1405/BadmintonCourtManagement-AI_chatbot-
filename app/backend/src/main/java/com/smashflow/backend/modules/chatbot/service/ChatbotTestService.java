
package com.smashflow.backend.modules.chatbot.service;

import org.springframework.stereotype.Service;

import com.smashflow.backend.modules.chatbot.client.GeminiClient;

@Service
public class ChatbotTestService {

    private final GeminiClient geminiClient;

    public ChatbotTestService(GeminiClient geminiClient) {
        this.geminiClient = geminiClient;
    }

    public String chat(String message) {

        return geminiClient.generateText(message);
    }
}

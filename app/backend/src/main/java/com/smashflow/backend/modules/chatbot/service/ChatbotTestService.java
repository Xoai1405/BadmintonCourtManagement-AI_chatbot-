
package com.smashflow.backend.modules.chatbot.service;

import java.util.List;

import org.springframework.stereotype.Service;

import com.smashflow.backend.modules.chatbot.client.GeminiClient;
import com.smashflow.backend.modules.chatbot.dto.request.ChatHistoryMessage;
import com.smashflow.backend.modules.chatbot.knowledge.FaqKnowledgeBase;
import com.smashflow.backend.modules.chatbot.prompt.ChatbotSystemPrompt;

@Service
public class ChatbotTestService {

    private final GeminiClient geminiClient;
    private final FaqKnowledgeBase faqKnowledgeBase;

    public ChatbotTestService(
            GeminiClient geminiClient,
            FaqKnowledgeBase faqKnowledgeBase) {
        this.geminiClient = geminiClient;
        this.faqKnowledgeBase = faqKnowledgeBase;
    }

    public String chat(
            String message,
            List<ChatHistoryMessage> history) {

        // 1. Lấy System Prompt
        String systemPrompt = ChatbotSystemPrompt.TEXT;

        // 2. Lấy FAQ Knowledge
        String faqContent = faqKnowledgeBase.getContent();

        // 3. Kết hợp System Prompt và FAQ
        String systemInstruction = systemPrompt
                + "\n\n"
                + "# VERIFIED FAQ KNOWLEDGE\n"
                + faqContent;

        // 4. Gửi message + system instruction + history
        return geminiClient.generateText(
                message,
                systemInstruction,
                history);
    }
}

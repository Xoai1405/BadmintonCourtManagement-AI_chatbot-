
package com.smashflow.backend.modules.chatbot.service;

import org.springframework.stereotype.Service;

import com.smashflow.backend.modules.chatbot.client.GeminiClient;
import com.smashflow.backend.modules.chatbot.knowledge.FaqKnowledgeBase;
import com.smashflow.backend.modules.chatbot.prompt.ChatbotSystemPrompt;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChatbotTestService {

    private final GeminiClient geminiClient;
    private final FaqKnowledgeBase faqKnowledgeBase;

    public String chat(String message) {

        // 1. Lấy System Prompt
        String systemPrompt = ChatbotSystemPrompt.TEXT;

        // 2. Lấy FAQ Knowledge
        String faqContent = faqKnowledgeBase.getContent();

        // 3. Kết hợp Prompt và Knowledge
        String systemInstruction = systemPrompt
                + "\n\n"
                + "# VERIFIED FAQ KNOWLEDGE\n"
                + "Dưới đây là kiến thức đã được xác minh "
                + "từ nghiệp vụ SmashFlow:\n\n"
                + faqContent;

        // 4. Gửi câu hỏi và toàn bộ ngữ cảnh đến Gemini
        return geminiClient.generateText(
                message,
                systemInstruction);
    }
}

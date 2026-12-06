
package com.smashflow.backend.modules.chatbot.dto;

import java.util.List;

public record GeminiChatRequest(
        List<Content> contents,
        GenerationConfig generationConfig) {

    public record Content(
            String role,
            List<Part> parts) {
    }

    public record Part(
            String text) {
    }

    public record GenerationConfig(
            double temperature,
            int maxOutputTokens) {
    }
}

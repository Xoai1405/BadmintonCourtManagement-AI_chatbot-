
package com.smashflow.backend.modules.chatbot.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;

public record GeminiChatRequest(

        @JsonProperty("system_instruction") SystemInstruction systemInstruction,

        List<Content> contents,

        GenerationConfig generationConfig

) {

    public record SystemInstruction(
            List<Part> parts) {
    }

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

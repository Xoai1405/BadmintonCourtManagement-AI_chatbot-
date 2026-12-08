
package com.smashflow.backend.modules.chatbot.dto;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GeminiChatResponse(

        List<Candidate> candidates,

        UsageMetadata usageMetadata

) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Candidate(
            Content content,
            String finishReason) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Content(
            String role,
            List<Part> parts) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Part(

            String text,

            @JsonProperty("functionCall") FunctionCall functionCall,

            @JsonProperty("functionResponse") FunctionResponse functionResponse,

            @JsonProperty("thoughtSignature") String thoughtSignature

    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record FunctionCall(
            String name,
            Map<String, Object> args) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record FunctionResponse(
            String name,
            Map<String, Object> response) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record UsageMetadata(
            Integer promptTokenCount,
            Integer candidatesTokenCount,
            Integer totalTokenCount) {
    }

    // Lấy nội dung văn bản từ response
    public String extractText() {

        if (candidates == null || candidates.isEmpty()) {
            return null;
        }

        Candidate candidate = candidates.get(0);

        if (candidate.content() == null
                || candidate.content().parts() == null) {
            return null;
        }

        return candidate.content().parts()
                .stream()
                .map(Part::text)
                .filter(text -> text != null && !text.isBlank())
                .collect(Collectors.joining("\n"));
    }

    // Lấy tất cả Function Call từ candidate đầu tiên
    public List<FunctionCall> extractFunctionCalls() {

        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }

        Candidate candidate = candidates.get(0);

        if (candidate.content() == null
                || candidate.content().parts() == null) {
            return List.of();
        }

        return candidate.content().parts()
                .stream()
                .map(Part::functionCall)
                .filter(functionCall -> functionCall != null)
                .toList();
    }

    // Kiểm tra Gemini có yêu cầu gọi function không
    public boolean hasFunctionCalls() {
        return !extractFunctionCalls().isEmpty();
    }
}

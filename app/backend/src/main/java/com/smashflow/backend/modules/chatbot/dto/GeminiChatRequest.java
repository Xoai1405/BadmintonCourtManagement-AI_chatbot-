
package com.smashflow.backend.modules.chatbot.dto;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GeminiChatRequest(

        @JsonProperty("systemInstruction") SystemInstruction systemInstruction,

        List<Content> contents,

        GenerationConfig generationConfig,

        @JsonInclude(JsonInclude.Include.NON_EMPTY) List<Tool> tools

) {

    // Constructor tương thích với request cũ
    public GeminiChatRequest(
            SystemInstruction systemInstruction,
            List<Content> contents,
            GenerationConfig generationConfig) {
        this(systemInstruction, contents, generationConfig, null);
    }

    public record SystemInstruction(
            List<Part> parts) {
    }

    public record Content(
            String role,
            List<Part> parts) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Part(
            String text,

            @JsonProperty("functionCall") FunctionCall functionCall,

            @JsonProperty("functionResponse") FunctionResponse functionResponse,

            @JsonProperty("thoughtSignature") String thoughtSignature) {

        // Dùng cho text thông thường
        public Part(String text) {
            this(text, null, null, null);
        }
    }

    public record GenerationConfig(
            double temperature,
            int maxOutputTokens) {
    }

    // Nhóm các function cung cấp cho Gemini
    public record Tool(
            List<FunctionDeclaration> functionDeclarations) {
    }

    // Mô tả một function
    public record FunctionDeclaration(
            String name,
            String description,
            FunctionParameters parameters) {
    }

    // Mô tả danh sách tham số của function
    public record FunctionParameters(
            String type,
            Map<String, ParameterProperty> properties,
            List<String> required) {
    }

    // Mô tả từng tham số
    public record ParameterProperty(

            String type,

            String description,

            @JsonProperty("enum") List<String> enumValues

    ) {
    }

    // Function Call được gửi lại trong hội thoại
    public record FunctionCall(
            String name,
            Map<String, Object> args) {
    }

    // Kết quả thực thi function được gửi lại Gemini
    public record FunctionResponse(
            String name,
            Map<String, Object> response) {
    }
}

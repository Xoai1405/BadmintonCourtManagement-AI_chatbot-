
package com.smashflow.backend.modules.chatbot.client;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.smashflow.backend.modules.chatbot.config.GeminiProperties;
import com.smashflow.backend.modules.chatbot.dto.GeminiChatRequest;
import com.smashflow.backend.modules.chatbot.dto.GeminiChatResponse;
import com.smashflow.backend.modules.chatbot.exception.GeminiApiException;
import com.smashflow.backend.modules.chatbot.prompt.ChatbotSystemPrompt;

import java.util.List;

@Component
public class GeminiClient {

    private final RestClient geminiRestClient;
    private final GeminiProperties properties;
    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);

    public GeminiClient(
            @Qualifier("geminiRestClient") RestClient geminiRestClient,
            GeminiProperties properties) {
        this.geminiRestClient = geminiRestClient;
        this.properties = properties;
    }

    public String generateText(String prompt, String systemInstruction) {

        if (!StringUtils.hasText(prompt)) {
            throw new IllegalArgumentException(
                    "Prompt must not be empty");
        }
        if (!StringUtils.hasText(systemInstruction)) {
            throw new IllegalArgumentException(
                    "System instruction must not be empty");
        }

        // 1. Tạo request gửi đến Gemini
        GeminiChatRequest request = new GeminiChatRequest(

                new GeminiChatRequest.SystemInstruction(
                        List.of(
                                new GeminiChatRequest.Part(
                                        systemInstruction))),

                List.of(
                        new GeminiChatRequest.Content(
                                "user",
                                List.of(
                                        new GeminiChatRequest.Part(prompt)))),

                new GeminiChatRequest.GenerationConfig(
                        0.4,
                        1024));

        try {

            // 2. Gọi Gemini API
            GeminiChatResponse response = geminiRestClient.post()
                    .uri(
                            "/v1beta/models/{model}:generateContent",
                            properties.model())
                    .body(request)
                    .retrieve()
                    .body(GeminiChatResponse.class);

            // 3. Kiểm tra response
            if (response == null) {
                throw new IllegalStateException(
                        "Gemini returned an empty response");
            }

            String result = response.extractText();

            if (!StringUtils.hasText(result)) {
                throw new IllegalStateException(
                        "Gemini returned no text content");
            }

            // 4. Trả nội dung câu trả lời
            return result;

        } catch (RestClientResponseException ex) {

            log.error(
                    "Gemini API returned HTTP {}: {}",
                    ex.getStatusCode().value(),
                    ex.getResponseBodyAsString(),
                    ex);

            throw new GeminiApiException(
                    "Gemini API request failed",
                    ex);

        } catch (RestClientException ex) {

            log.error(
                    "Cannot connect to Gemini API: {}",
                    ex.getMessage(),
                    ex);

            throw new GeminiApiException(
                    "Cannot connect to Gemini API",
                    ex);
        }
    }
}

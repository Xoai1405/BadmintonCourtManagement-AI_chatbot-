
package com.smashflow.backend.modules.chatbot.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.smashflow.backend.modules.chatbot.config.GeminiProperties;
import com.smashflow.backend.modules.chatbot.dto.GeminiChatRequest;
import com.smashflow.backend.modules.chatbot.dto.GeminiChatResponse;
import com.smashflow.backend.modules.chatbot.dto.request.ChatHistoryMessage;
import com.smashflow.backend.modules.chatbot.exception.GeminiApiException;

@Component
public class GeminiClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);

    private final RestClient geminiRestClient;
    private final GeminiProperties properties;

    public GeminiClient(
            @Qualifier("geminiRestClient") RestClient geminiRestClient,
            GeminiProperties properties) {
        this.geminiRestClient = geminiRestClient;
        this.properties = properties;
    }

    public String generateText(
            String prompt,
            String systemInstruction,
            List<ChatHistoryMessage> history) {

        // 1. Validate input
        if (!StringUtils.hasText(prompt)) {
            throw new IllegalArgumentException(
                    "Prompt must not be empty");
        }

        if (!StringUtils.hasText(systemInstruction)) {
            throw new IllegalArgumentException(
                    "System instruction must not be empty");
        }

        // 2. Build Gemini request
        GeminiChatRequest request = buildRequest(
                prompt,
                systemInstruction,
                history);

        try {

            // 3. Call Gemini API
            GeminiChatResponse response = geminiRestClient.post()
                    .uri(
                            "/v1beta/models/{model}:generateContent",
                            properties.model())
                    .body(request)
                    .retrieve()
                    .body(GeminiChatResponse.class);

            // 4. Validate response
            if (response == null) {
                throw new GeminiApiException(
                        "Gemini returned an empty response");
            }

            String result = response.extractText();

            if (!StringUtils.hasText(result)) {
                throw new GeminiApiException(
                        "Gemini returned no text content");
            }

            // 5. Return AI response
            return result;

        } catch (GeminiApiException ex) {
            throw ex;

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

    /**
     * Build request containing:
     * - System Instruction
     * - Conversation History
     * - Current User Message
     * - Generation Configuration
     */
    private GeminiChatRequest buildRequest(
            String prompt,
            String systemInstruction,
            List<ChatHistoryMessage> history) {

        List<GeminiChatRequest.Content> contents = new ArrayList<>();

        // 1. Add previous conversation history
        if (history != null) {

            for (ChatHistoryMessage message : history) {

                if (message == null
                        || !StringUtils.hasText(message.content())
                        || !StringUtils.hasText(message.role())) {
                    throw new IllegalArgumentException(
                            "Conversation history contains invalid message");
                }

                String role = message.role()
                        .toLowerCase(Locale.ROOT);

                if (!role.equals("user")
                        && !role.equals("model")) {
                    throw new IllegalArgumentException(
                            "Invalid conversation role: " + role);
                }

                contents.add(
                        new GeminiChatRequest.Content(
                                role,
                                List.of(
                                        new GeminiChatRequest.Part(
                                                message.content()))));
            }
        }

        // 2. Add current user message
        contents.add(
                new GeminiChatRequest.Content(
                        "user",
                        List.of(
                                new GeminiChatRequest.Part(prompt))));

        // 3. Build complete Gemini request
        return new GeminiChatRequest(

                // System Prompt + FAQ Knowledge
                new GeminiChatRequest.SystemInstruction(
                        List.of(
                                new GeminiChatRequest.Part(
                                        systemInstruction))),

                // Conversation History + Current Message
                contents,

                // Generation Configuration
                new GeminiChatRequest.GenerationConfig(
                        0.4,
                        1024));
    }
}

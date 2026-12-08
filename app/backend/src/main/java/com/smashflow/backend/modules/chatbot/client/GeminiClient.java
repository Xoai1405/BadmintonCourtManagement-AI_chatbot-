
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
import com.smashflow.backend.modules.chatbot.tool.GeminiToolDefinitions;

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

    /**
     * Gọi Gemini API thông thường, không cung cấp Tools.
     */
    public String generateText(
            String prompt,
            String systemInstruction,
            List<ChatHistoryMessage> history) {

        GeminiChatRequest request = buildRequest(
                prompt,
                systemInstruction,
                history,
                null);

        GeminiChatResponse response = sendRequest(request);

        String result = response.extractText();

        if (!StringUtils.hasText(result)) {
            throw new GeminiApiException(
                    "Gemini returned no text content");
        }

        return result;
    }

    /**
     * Gọi Gemini API và cung cấp các Function Declaration.
     *
     * Method trả về toàn bộ response để Service có thể
     * kiểm tra text hoặc Function Call.
     */
    public GeminiChatResponse generateResponseWithTools(
            String prompt,
            String systemInstruction,
            List<ChatHistoryMessage> history) {

        GeminiChatRequest request = buildRequest(
                prompt,
                systemInstruction,
                history,
                GeminiToolDefinitions.getTools());

        return sendRequest(request);
    }

    /**
     * Xây dựng request Gemini.
     */
    private GeminiChatRequest buildRequest(
            String prompt,
            String systemInstruction,
            List<ChatHistoryMessage> history,
            List<GeminiChatRequest.Tool> tools) {

        if (!StringUtils.hasText(prompt)) {
            throw new IllegalArgumentException(
                    "Prompt must not be empty");
        }

        if (!StringUtils.hasText(systemInstruction)) {
            throw new IllegalArgumentException(
                    "System instruction must not be empty");
        }

        List<GeminiChatRequest.Content> contents = new ArrayList<>();

        // 1. Thêm Conversation History
        if (history != null) {

            for (ChatHistoryMessage message : history) {

                if (message == null
                        || !StringUtils.hasText(message.role())
                        || !StringUtils.hasText(message.content())) {

                    throw new IllegalArgumentException(
                            "Invalid conversation history");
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

        // 2. Thêm câu hỏi hiện tại
        contents.add(
                new GeminiChatRequest.Content(
                        "user",
                        List.of(
                                new GeminiChatRequest.Part(prompt))));

        // 3. Tạo request
        return new GeminiChatRequest(

                new GeminiChatRequest.SystemInstruction(
                        List.of(
                                new GeminiChatRequest.Part(
                                        systemInstruction))),

                contents,

                new GeminiChatRequest.GenerationConfig(
                        0.4,
                        1024),

                tools);
    }

    /**
     * Thực hiện HTTP request đến Gemini.
     */
    private GeminiChatResponse sendRequest(
            GeminiChatRequest request) {

        try {

            GeminiChatResponse response = geminiRestClient.post()
                    .uri(
                            "/v1beta/models/{model}:generateContent",
                            properties.model())
                    .body(request)
                    .retrieve()
                    .body(GeminiChatResponse.class);

            if (response == null) {
                throw new GeminiApiException(
                        "Gemini returned an empty response");
            }

            return response;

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

    public GeminiChatResponse generateResponseWithToolsUsingContents(
            List<GeminiChatRequest.Content> contents,
            String systemInstruction) {
        if (contents == null || contents.isEmpty()) {
            throw new IllegalArgumentException(
                    "Contents must not be empty");
        }

        // Tạo template để tái sử dụng cấu hình hiện tại.
        // Placeholder này sẽ không được gửi đến Gemini.
        GeminiChatRequest template = buildRequest(
                "internal-placeholder",
                systemInstruction,
                List.of(),
                GeminiToolDefinitions.getTools());

        // Thay contents của template bằng lịch sử hội thoại
        // thực tế, bao gồm Function Call và Function Response.
        GeminiChatRequest request = new GeminiChatRequest(
                template.systemInstruction(),
                contents,
                template.generationConfig(),
                template.tools());

        return sendRequest(request);
    }
}

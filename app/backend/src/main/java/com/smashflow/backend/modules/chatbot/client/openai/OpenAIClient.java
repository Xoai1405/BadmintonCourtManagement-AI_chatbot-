
package com.smashflow.backend.modules.chatbot.client.openai;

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

import com.smashflow.backend.modules.chatbot.ai.ChatModelClient;
import com.smashflow.backend.modules.chatbot.ai.ChatModelException;
import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelInputItem;
import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelRequest;
import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelResponse;
import com.smashflow.backend.modules.chatbot.config.OpenAIProperties;
import com.smashflow.backend.modules.chatbot.client.openai.dto.OpenAIResponsesRequest;
import com.smashflow.backend.modules.chatbot.client.openai.dto.OpenAIResponsesResponse;

@Component
public class OpenAIClient implements ChatModelClient {

    private static final Logger log = LoggerFactory.getLogger(OpenAIClient.class);

    private static final int DEFAULT_MAX_OUTPUT_TOKENS = 1024;

    private final RestClient openAIRestClient;
    private final OpenAIProperties properties;

    public OpenAIClient(
            @Qualifier("openAIRestClient") RestClient openAIRestClient,
            OpenAIProperties properties) {
        this.openAIRestClient = openAIRestClient;
        this.properties = properties;
    }

    /**
     * Gửi request trung lập đến OpenAI Responses API.
     *
     * Mốc này chỉ xử lý message thông thường.
     * Tool Calling sẽ được bổ sung ở mốc tiếp theo.
     */
    @Override
    public ChatModelResponse generate(ChatModelRequest request) {

        validateRequest(request);

        OpenAIResponsesRequest openAIRequest = buildRequest(request);

        OpenAIResponsesResponse response = sendRequest(openAIRequest);

        String text = response.extractText();

        if (!StringUtils.hasText(text)) {
            throw new ChatModelException(
                    "OpenAI returned no text content. Status: "
                            + response.status());
        }

        return new ChatModelResponse(
                text,
                List.of(),
                response.status());
    }

    /**
     * Kiểm tra request trước khi gửi đến provider.
     */
    private void validateRequest(ChatModelRequest request) {

        if (request == null) {
            throw new IllegalArgumentException(
                    "Chat model request must not be null");
        }

        if (!StringUtils.hasText(request.instructions())) {
            throw new IllegalArgumentException(
                    "Model instructions must not be empty");
        }

        if (request.input() == null || request.input().isEmpty()) {
            throw new IllegalArgumentException(
                    "Model input must not be empty");
        }

        // Tool definitions được hỗ trợ ở mốc 3.
        if (request.tools() != null && !request.tools().isEmpty()) {
            throw new ChatModelException(
                    "Function Calling is not implemented in this milestone");
        }
    }

    /**
     * Chuyển request trung lập sang định dạng Responses API.
     */
    private OpenAIResponsesRequest buildRequest(
            ChatModelRequest request) {

        List<OpenAIResponsesRequest.InputMessage> input = new ArrayList<>();

        for (ChatModelInputItem item : request.input()) {

            if (item == null
                    || item.type() != ChatModelInputItem.Type.MESSAGE) {

                throw new ChatModelException(
                        "Only normal conversation messages are supported "
                                + "in this milestone");
            }

            if (item.role() == null
                    || !StringUtils.hasText(item.content())) {

                throw new IllegalArgumentException(
                        "Invalid conversation message");
            }

            String role = item.role()
                    .name()
                    .toLowerCase(Locale.ROOT);

            input.add(
                    new OpenAIResponsesRequest.InputMessage(
                            role,
                            item.content()));
        }

        int maxOutputTokens = request.maxOutputTokens() != null
                ? request.maxOutputTokens()
                : DEFAULT_MAX_OUTPUT_TOKENS;

        if (maxOutputTokens <= 0) {
            throw new IllegalArgumentException(
                    "Max output tokens must be greater than zero");
        }

        return new OpenAIResponsesRequest(
                properties.model(),
                request.instructions(),
                input,
                maxOutputTokens);
    }

    /**
     * Gọi OpenAI Responses API.
     */
    private OpenAIResponsesResponse sendRequest(
            OpenAIResponsesRequest request) {

        try {

            OpenAIResponsesResponse response = openAIRestClient.post()
                    .uri("/responses")
                    .body(request)
                    .retrieve()
                    .body(OpenAIResponsesResponse.class);

            if (response == null) {
                throw new ChatModelException(
                        "OpenAI returned an empty response");
            }

            return response;

        } catch (ChatModelException ex) {

            throw ex;

        } catch (RestClientResponseException ex) {

            log.error(
                    "OpenAI API returned HTTP {}: {}",
                    ex.getStatusCode().value(),
                    ex.getResponseBodyAsString());

            throw new ChatModelException(
                    "OpenAI API request failed with HTTP "
                            + ex.getStatusCode().value(),
                    ex);

        } catch (RestClientException ex) {

            log.error(
                    "Cannot connect to OpenAI API: {}",
                    ex.getMessage());

            throw new ChatModelException(
                    "Cannot connect to OpenAI API",
                    ex);
        }
    }
}

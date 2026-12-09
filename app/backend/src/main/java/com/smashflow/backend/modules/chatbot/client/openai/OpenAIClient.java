
package com.smashflow.backend.modules.chatbot.client.openai;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.smashflow.backend.modules.chatbot.ai.ChatModelClient;
import com.smashflow.backend.modules.chatbot.ai.ChatModelException;
import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelInputItem;
import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelRequest;
import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelResponse;
import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelToolCall;
import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelToolDefinition;
import com.smashflow.backend.modules.chatbot.config.OpenAIProperties;
import com.smashflow.backend.modules.chatbot.client.openai.dto.OpenAIResponsesRequest;
import com.smashflow.backend.modules.chatbot.client.openai.dto.OpenAIResponsesResponse;

@Component
public class OpenAIClient implements ChatModelClient {

        private static final Logger log = LoggerFactory.getLogger(OpenAIClient.class);

        private static final int DEFAULT_MAX_OUTPUT_TOKENS = 1024;

        private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
        };

        private final RestClient openAIRestClient;
        private final OpenAIProperties properties;
        private final ObjectMapper objectMapper;

        public OpenAIClient(
                        @Qualifier("openAIRestClient") RestClient openAIRestClient,
                        OpenAIProperties properties,
                        ObjectMapper objectMapper) {
                this.openAIRestClient = openAIRestClient;
                this.properties = properties;
                this.objectMapper = objectMapper;
        }

        /**
         * Gửi request trung lập đến OpenAI Responses API.
         *
         * Hỗ trợ:
         * - Message thông thường.
         * - Function Calling.
         * - Function Call Output.
         */
        @Override
        public ChatModelResponse generate(ChatModelRequest request) {

                validateRequest(request);

                OpenAIResponsesRequest openAIRequest = buildRequest(request);

                OpenAIResponsesResponse response = sendRequest(openAIRequest);

                String text = response.extractText();

                List<ChatModelToolCall> toolCalls = extractToolCalls(response);

                // Function Calling có thể không đi kèm output text.
                if (!StringUtils.hasText(text) && toolCalls.isEmpty()) {
                        throw new ChatModelException(
                                        "OpenAI returned neither text nor function calls. "
                                                        + "Status: " + response.status());
                }

                return new ChatModelResponse(
                                response.id(),
                                text,
                                toolCalls,
                                response.status());
        }

        /**
         * Validate request trước khi gửi provider.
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

                if (request.maxOutputTokens() != null
                                && request.maxOutputTokens() <= 0) {

                        throw new IllegalArgumentException(
                                        "Max output tokens must be greater than zero");
                }
        }

        /**
         * Chuyển request trung lập thành request của OpenAI.
         */
        private OpenAIResponsesRequest buildRequest(
                        ChatModelRequest request) {

                List<OpenAIResponsesRequest.InputItem> input = new ArrayList<>();

                for (ChatModelInputItem item : request.input()) {

                        if (item == null || item.type() == null) {
                                throw new IllegalArgumentException(
                                                "Input item type must not be null");
                        }

                        switch (item.type()) {

                                case MESSAGE -> input.add(
                                                buildMessageItem(item));

                                case TOOL_CALL -> input.add(
                                                buildToolCallItem(item));

                                case TOOL_RESULT -> input.add(
                                                buildToolResultItem(item));
                        }
                }

                List<OpenAIResponsesRequest.Tool> tools = buildTools(request.tools());

                int maxOutputTokens = request.maxOutputTokens() != null
                                ? request.maxOutputTokens()
                                : DEFAULT_MAX_OUTPUT_TOKENS;

                return new OpenAIResponsesRequest(
                                properties.model(),
                                request.instructions(),
                                input,
                                tools.isEmpty() ? null : tools,
                                request.continuationToken(),
                                maxOutputTokens);
        }

        /**
         * Chuyển Message thông thường.
         */
        private OpenAIResponsesRequest.InputItem buildMessageItem(
                        ChatModelInputItem item) {

                if (item.role() == null
                                || !StringUtils.hasText(item.content())) {

                        throw new IllegalArgumentException(
                                        "Invalid conversation message");
                }

                String role = item.role()
                                .name()
                                .toLowerCase(Locale.ROOT);

                return new OpenAIResponsesRequest.InputItem(
                                null,
                                role,
                                item.content(),
                                null,
                                null,
                                null,
                                null);
        }

        /**
         * Chuyển Function Call thành input item.
         */
        private OpenAIResponsesRequest.InputItem buildToolCallItem(
                        ChatModelInputItem item) {

                if (!StringUtils.hasText(item.callId())
                                || !StringUtils.hasText(item.name())) {

                        throw new IllegalArgumentException(
                                        "Function call ID and name are required");
                }

                String arguments = serializeJson(item.arguments());

                return new OpenAIResponsesRequest.InputItem(
                                "function_call",
                                null,
                                null,
                                item.callId(),
                                item.name(),
                                arguments,
                                null);
        }

        /**
         * Chuyển Function Result thành input item.
         */
        private OpenAIResponsesRequest.InputItem buildToolResultItem(
                        ChatModelInputItem item) {

                if (!StringUtils.hasText(item.callId())) {
                        throw new IllegalArgumentException(
                                        "Function result call ID is required");
                }

                String output = serializeJson(item.output());

                return new OpenAIResponsesRequest.InputItem(
                                "function_call_output",
                                null,
                                null,
                                item.callId(),
                                null,
                                null,
                                output);
        }

        /**
         * Chuyển các Tool Definition sang định dạng OpenAI.
         */
        private List<OpenAIResponsesRequest.Tool> buildTools(
                        List<ChatModelToolDefinition> definitions) {

                if (definitions == null || definitions.isEmpty()) {
                        return List.of();
                }

                return definitions.stream()
                                .map(definition -> {

                                        if (!StringUtils.hasText(definition.name())
                                                        || definition.parameters() == null
                                                        || definition.parameters().isEmpty()) {

                                                throw new IllegalArgumentException(
                                                                "Invalid tool definition");
                                        }

                                        return new OpenAIResponsesRequest.Tool(
                                                        "function",
                                                        definition.name(),
                                                        definition.description(),
                                                        definition.parameters(),
                                                        definition.strict());
                                })
                                .toList();
        }

        /**
         * Chuyển Function Call Response của OpenAI
         * thành DTO trung lập.
         */
        private List<ChatModelToolCall> extractToolCalls(
                        OpenAIResponsesResponse response) {

                List<OpenAIResponsesResponse.OutputItem> calls = response.extractFunctionCalls();

                List<ChatModelToolCall> result = new ArrayList<>();

                for (OpenAIResponsesResponse.OutputItem item : calls) {

                        if (!StringUtils.hasText(item.callId())
                                        || !StringUtils.hasText(item.name())) {

                                throw new ChatModelException(
                                                "OpenAI returned an invalid function call");
                        }

                        Map<String, Object> arguments = parseArguments(item.arguments());

                        result.add(new ChatModelToolCall(
                                        item.callId(),
                                        item.name(),
                                        arguments));
                }

                return result;
        }

        /**
         * Parse JSON arguments do model trả về.
         */
        private Map<String, Object> parseArguments(String arguments) {

                if (!StringUtils.hasText(arguments)) {
                        return Map.of();
                }

                try {

                        Map<String, Object> result = objectMapper.readValue(arguments, MAP_TYPE);

                        return result == null ? Map.of() : result;

                } catch (JsonProcessingException ex) {

                        throw new ChatModelException(
                                        "OpenAI returned invalid function arguments",
                                        ex);
                }
        }

        /**
         * Serialize Map thành JSON String.
         */
        private String serializeJson(Map<String, Object> value) {

                try {
                        return objectMapper.writeValueAsString(
                                        value == null ? Map.of() : value);

                } catch (JsonProcessingException ex) {

                        throw new ChatModelException(
                                        "Cannot serialize function data",
                                        ex);
                }
        }

        /**
         * Gửi request đến OpenAI Responses API.
         */
        private OpenAIResponsesResponse sendRequest(
                        OpenAIResponsesRequest request) {

                try {

                        OpenAIResponsesResponse response = openAIRestClient.post()
                                        .uri("/v1/responses")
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

                        // Không log API Key.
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

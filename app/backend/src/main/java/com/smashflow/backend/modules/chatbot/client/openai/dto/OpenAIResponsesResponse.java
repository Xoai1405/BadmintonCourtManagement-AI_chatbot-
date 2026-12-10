
package com.smashflow.backend.modules.chatbot.client.openai.dto;

import java.util.List;
import java.util.stream.Collectors;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OpenAIResponsesResponse(

        String id,

        String status,

        List<OutputItem> output

) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record OutputItem(

            String type,

            String role,

            List<ContentPart> content,

            @JsonProperty("call_id") String callId,

            String name,

            String arguments

    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ContentPart(
            String type,
            String text) {
    }

    /**
     * Lấy toàn bộ output_text từ các message.
     */
    public String extractText() {

        if (output == null || output.isEmpty()) {
            return "";
        }

        return output.stream()
                .filter(item -> "message".equals(item.type()))
                .filter(item -> item.content() != null)
                .flatMap(item -> item.content().stream())
                .filter(part -> "output_text".equals(part.type()))
                .map(ContentPart::text)
                .filter(text -> text != null && !text.isBlank())
                .collect(Collectors.joining("\n"));
    }

    /**
     * Lấy các Function Call do model yêu cầu.
     */
    public List<OutputItem> extractFunctionCalls() {

        if (output == null) {
            return List.of();
        }

        return output.stream()
                .filter(item -> "function_call".equals(item.type()))
                .toList();
    }
}

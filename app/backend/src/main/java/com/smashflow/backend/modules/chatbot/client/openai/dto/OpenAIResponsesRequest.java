
package com.smashflow.backend.modules.chatbot.client.openai.dto;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record OpenAIResponsesRequest(

        String model,

        String instructions,

        List<InputItem> input,

        List<Tool> tools,

        @JsonProperty("max_output_tokens") Integer maxOutputTokens

) {

    /**
     * Input item chung của Responses API.
     *
     * Có thể biểu diễn:
     * - Message thông thường.
     * - Function Call.
     * - Function Call Output.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record InputItem(

            String type,

            String role,

            String content,

            @JsonProperty("call_id") String callId,

            String name,

            String arguments,

            String output

    ) {
    }

    /**
     * Function tool definition theo Responses API.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Tool(

            String type,

            String name,

            String description,

            Map<String, Object> parameters,

            Boolean strict

    ) {
    }
}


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

                @JsonProperty("previous_response_id") String previousResponseId,

                @JsonProperty("max_output_tokens") Integer maxOutputTokens

) {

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

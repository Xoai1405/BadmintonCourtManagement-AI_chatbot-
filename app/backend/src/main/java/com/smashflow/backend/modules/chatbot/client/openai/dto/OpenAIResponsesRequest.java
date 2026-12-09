package com.smashflow.backend.modules.chatbot.client.openai.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record OpenAIResponsesRequest(

        String model,

        String instructions,

        List<InputMessage> input,

        @JsonProperty("max_output_tokens") Integer maxOutputTokens

) {

    public record InputMessage(
            String role,
            String content) {
    }
}
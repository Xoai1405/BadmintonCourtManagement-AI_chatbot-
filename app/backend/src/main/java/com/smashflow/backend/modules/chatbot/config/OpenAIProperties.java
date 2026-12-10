package com.smashflow.backend.modules.chatbot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;

@Validated
@ConfigurationProperties(prefix = "openai.api")
public record OpenAIProperties(

        @NotBlank String baseUrl,

        @NotBlank String apiKey,

        @NotBlank String model

) {
}
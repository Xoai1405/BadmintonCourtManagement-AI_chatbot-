
package com.smashflow.backend.modules.chatbot.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.databind.ObjectMapper;

@Configuration
@EnableConfigurationProperties(OpenAIProperties.class)
public class OpenAIConfig {

        @Bean
        public RestClient openAIRestClient(
                        OpenAIProperties properties) {

                return RestClient.builder()
                                .baseUrl(properties.baseUrl())
                                .defaultHeader(
                                                HttpHeaders.CONTENT_TYPE,
                                                MediaType.APPLICATION_JSON_VALUE)
                                .defaultHeader(
                                                HttpHeaders.AUTHORIZATION,
                                                "Bearer " + properties.apiKey())
                                .build();
        }

        /**
         * ObjectMapper dùng để chuyển đổi JSON
         * trong quá trình xử lý Function Calling.
         */
        @Bean
        public ObjectMapper openAIObjectMapper() {
                return new ObjectMapper();
        }
}

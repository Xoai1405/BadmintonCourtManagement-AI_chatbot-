
package com.smashflow.backend.modules.chatbot.knowledge;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

@Component
public class FaqKnowledgeBase {

    private final String content;

    public FaqKnowledgeBase(ResourceLoader resourceLoader) {

        Resource resource = resourceLoader.getResource(
                "classpath:chatbot/faq-vi.md");

        try (InputStream inputStream = resource.getInputStream()) {

            this.content = new String(
                    inputStream.readAllBytes(),
                    StandardCharsets.UTF_8);

        } catch (IOException ex) {

            throw new IllegalStateException(
                    "Cannot load SmashFlow FAQ knowledge",
                    ex);
        }
    }

    public String getContent() {
        return content;
    }
}

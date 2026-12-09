
package com.smashflow.backend.modules.chatbot.ai.dto;

import java.util.List;

/**
 * Request trung lập gửi đến AI Model.
 */
public record ChatModelRequest(

                String instructions,

                List<ChatModelInputItem> input,

                List<ChatModelToolDefinition> tools,

                // Token để tiếp tục lượt hội thoại trước.
                String continuationToken,

                Integer maxOutputTokens

) {

        public ChatModelRequest {
                input = input == null
                                ? List.of()
                                : List.copyOf(input);

                tools = tools == null
                                ? List.of()
                                : List.copyOf(tools);
        }
}

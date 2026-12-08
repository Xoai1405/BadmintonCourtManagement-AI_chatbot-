
package com.smashflow.backend.modules.chatbot.dto.response;

import java.util.List;
import java.util.Map;

public record ChatbotToolTestResponse(

        String reply,

        List<FunctionCallInfo> functionCalls,

        String finishReason

) {

    public record FunctionCallInfo(
            String name,
            Map<String, Object> args) {
    }
}

package com.smashflow.backend.modules.chatbot.ai;

import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelRequest;
import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelResponse;

/**
 * Hợp đồng chung để giao tiếp với các AI Model Provider.
 * 
 */
public interface ChatModelClient {

    ChatModelResponse generate(ChatModelRequest request);
}
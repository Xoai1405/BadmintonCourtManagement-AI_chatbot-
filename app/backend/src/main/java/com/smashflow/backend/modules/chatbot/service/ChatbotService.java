
package com.smashflow.backend.modules.chatbot.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.smashflow.backend.modules.chatbot.client.GeminiClient;
import com.smashflow.backend.modules.chatbot.dto.GeminiChatRequest;
import com.smashflow.backend.modules.chatbot.dto.GeminiChatResponse;
import com.smashflow.backend.modules.chatbot.dto.GeminiChatResponse.FunctionCall;
import com.smashflow.backend.modules.chatbot.dto.request.ChatHistoryMessage;
import com.smashflow.backend.modules.chatbot.dto.response.ChatbotTestResponse;
import com.smashflow.backend.modules.chatbot.dto.response.ChatbotToolTestResponse;
import com.smashflow.backend.modules.chatbot.exception.GeminiApiException;
import com.smashflow.backend.modules.chatbot.knowledge.FaqKnowledgeBase;
import com.smashflow.backend.modules.chatbot.prompt.ChatbotSystemPrompt;
import com.smashflow.backend.modules.chatbot.tool.ChatbotToolDispatcher;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChatbotService {

        private static final int MAX_TOOL_ROUNDS = 3;

        private final GeminiClient geminiClient;
        private final FaqKnowledgeBase faqKnowledgeBase;
        private final ChatbotToolDispatcher chatbotToolDispatcher;

        /**
         * Tạo System Instruction chung cho chatbot.
         * Bao gồm System Prompt và FAQ Knowledge đã xác thực.
         */
        private String buildSystemInstruction() {
                String formattingRules = """
                                # RESPONSE FORMATTING

                                - Luôn trả lời bằng tiếng Việt.
                                - Sử dụng Markdown khi phù hợp.
                                - Dùng **bold** cho tên sân, giá tiền và thông tin quan trọng.
                                - Sử dụng danh sách khi trình bày nhiều lựa chọn.
                                - Dùng bảng khi cần so sánh nhiều sân hoặc nhiều mức giá.
                                - Giữ câu trả lời ngắn gọn, dễ đọc trên giao diện điện thoại.
                                - Không tự tạo URL hoặc thông tin sân không có trong dữ liệu backend.
                                - Không sử dụng quá nhiều tiêu đề trong một câu trả lời.
                                """;

                return ChatbotSystemPrompt.TEXT
                                + "\n\n"
                                + formattingRules
                                + "\n\n"
                                + "# VERIFIED FAQ KNOWLEDGE\n"
                                + faqKnowledgeBase.getContent();
        }

        /**
         * Chat thông thường, chưa sử dụng Function Calling.
         */
        public String chat(
                        String message,
                        List<ChatHistoryMessage> history) {

                return geminiClient.generateText(
                                message,
                                buildSystemInstruction(),
                                history);
        }

        /**
         * Kiểm tra Gemini có nhận diện và yêu cầu gọi Function hay không.
         * Phương thức này chỉ dùng để debug.
         */
        public ChatbotToolTestResponse testFunctionCalling(
                        String message,
                        List<ChatHistoryMessage> history) {

                GeminiChatResponse response = geminiClient.generateResponseWithTools(
                                message,
                                buildSystemInstruction(),
                                history);

                List<ChatbotToolTestResponse.FunctionCallInfo> functionCalls = response.extractFunctionCalls()
                                .stream()
                                .map(functionCall -> new ChatbotToolTestResponse.FunctionCallInfo(
                                                functionCall.name(),
                                                functionCall.args()))
                                .toList();

                String reply = response.extractText();

                String finishReason = null;

                if (response.candidates() != null
                                && !response.candidates().isEmpty()) {

                        finishReason = response.candidates()
                                        .get(0)
                                        .finishReason();
                }

                return new ChatbotToolTestResponse(
                                reply,
                                functionCalls,
                                finishReason);
        }

        /**
         * Chat hoàn chỉnh có sử dụng Function Calling.
         *
         * Gemini có thể yêu cầu backend thực thi một hoặc nhiều function.
         * Backend gửi kết quả trở lại Gemini để tạo câu trả lời cuối cùng.
         */
        public String chatWithTools(
                        String message,
                        List<ChatHistoryMessage> history) {

                String systemInstruction = buildSystemInstruction();

                // 1. Xây dựng lịch sử hội thoại.
                List<GeminiChatRequest.Content> contents = new ArrayList<>();

                if (history != null) {
                        for (ChatHistoryMessage item : history) {

                                contents.add(new GeminiChatRequest.Content(
                                                item.role().toLowerCase(Locale.ROOT),
                                                List.of(new GeminiChatRequest.Part(item.content()))));
                        }
                }

                // 2. Thêm câu hỏi hiện tại.
                contents.add(new GeminiChatRequest.Content(
                                "user",
                                List.of(new GeminiChatRequest.Part(message))));

                // 3. Gửi câu hỏi đến Gemini cùng danh sách Tools.
                GeminiChatResponse response = geminiClient.generateResponseWithToolsUsingContents(
                                contents,
                                systemInstruction);

                int toolRounds = 0;

                // 4. Xử lý các Function Call mà Gemini yêu cầu.
                while (response.hasFunctionCalls()
                                && toolRounds < MAX_TOOL_ROUNDS) {

                        if (response.candidates() == null
                                        || response.candidates().isEmpty()
                                        || response.candidates().get(0).content() == null) {

                                throw new GeminiApiException(
                                                "Gemini không trả về nội dung hợp lệ.");
                        }

                        // Lấy nội dung phản hồi từ model.
                        GeminiChatResponse.Content modelContent = response.candidates().get(0).content();

                        // Giữ nguyên functionCall và thoughtSignature.
                        contents.add(convertModelContent(modelContent));

                        // Chuẩn bị danh sách Function Response.
                        List<GeminiChatRequest.Part> functionResponseParts = new ArrayList<>();

                        List<FunctionCall> functionCalls = response.extractFunctionCalls();

                        for (FunctionCall functionCall : functionCalls) {

                                Map<String, Object> toolResult;

                                try {

                                        // Backend thực thi function.
                                        toolResult = chatbotToolDispatcher.dispatch(
                                                        functionCall);

                                } catch (IllegalArgumentException ex) {

                                        // Chỉ trả lỗi tham số/nghiệp vụ có thể xử lý
                                        // về cho Gemini.
                                        String errorMessage = ex.getMessage();

                                        if (errorMessage == null || errorMessage.isBlank()) {
                                                errorMessage = "Tham số function không hợp lệ.";
                                        }

                                        toolResult = Map.of(
                                                        "success", false,
                                                        "message", errorMessage);
                                }

                                // Đóng gói kết quả theo chuẩn Gemini Function Response.
                                functionResponseParts.add(
                                                new GeminiChatRequest.Part(
                                                                null,
                                                                null,
                                                                new GeminiChatRequest.FunctionResponse(
                                                                                functionCall.name(),
                                                                                toolResult),
                                                                null));
                        }

                        // Gửi các Function Response trở lại Gemini.
                        contents.add(new GeminiChatRequest.Content(
                                        "user",
                                        functionResponseParts));

                        // 5. Gọi Gemini lần tiếp theo để xử lý kết quả.
                        response = geminiClient.generateResponseWithToolsUsingContents(
                                        contents,
                                        systemInstruction);

                        toolRounds++;
                }

                // 6. Nếu Gemini tiếp tục yêu cầu gọi Tool sau 3 vòng,
                // dừng để tránh vòng lặp không giới hạn.
                if (response.hasFunctionCalls()) {

                        return "Mình chưa thể hoàn tất yêu cầu này. "
                                        + "Bạn thử hỏi lại với thông tin cụ thể hơn nhé.";
                }

                // 7. Lấy câu trả lời cuối cùng từ Gemini.
                String reply = response.extractText();

                if (reply == null || reply.isBlank()) {

                        throw new GeminiApiException(
                                        "Gemini không trả về câu trả lời.");
                }

                return reply;
        }

        /**
         * Chuyển đổi nội dung Model Response sang Request Content.
         *
         * Cần giữ nguyên thoughtSignature nếu Gemini trả về,
         * đặc biệt trong quá trình Function Calling.
         */
        private GeminiChatRequest.Content convertModelContent(
                        GeminiChatResponse.Content modelContent) {

                if (modelContent.parts() == null
                                || modelContent.parts().isEmpty()) {

                        throw new GeminiApiException(
                                        "Gemini trả về nội dung model rỗng.");
                }

                List<GeminiChatRequest.Part> parts = new ArrayList<>();

                for (GeminiChatResponse.Part part : modelContent.parts()) {

                        GeminiChatRequest.FunctionCall functionCall = null;

                        if (part.functionCall() != null) {

                                functionCall = new GeminiChatRequest.FunctionCall(
                                                part.functionCall().name(),
                                                part.functionCall().args());
                        }

                        GeminiChatRequest.FunctionResponse functionResponse = null;

                        if (part.functionResponse() != null) {

                                functionResponse = new GeminiChatRequest.FunctionResponse(
                                                part.functionResponse().name(),
                                                part.functionResponse().response());
                        }

                        parts.add(new GeminiChatRequest.Part(
                                        part.text(),
                                        functionCall,
                                        functionResponse,
                                        part.thoughtSignature()));
                }

                return new GeminiChatRequest.Content(
                                "model",
                                parts);
        }
}

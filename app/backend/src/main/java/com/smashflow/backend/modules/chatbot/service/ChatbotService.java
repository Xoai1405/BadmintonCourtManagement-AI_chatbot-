
package com.smashflow.backend.modules.chatbot.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.smashflow.backend.modules.chatbot.ai.ChatModelClient;
import com.smashflow.backend.modules.chatbot.ai.ChatModelException;
import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelInputItem;
import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelRequest;
import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelResponse;
import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelToolCall;
import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelToolDefinition;
import com.smashflow.backend.modules.chatbot.dto.request.ChatHistoryMessage;
import com.smashflow.backend.modules.chatbot.dto.response.ChatbotCourtCardResponse;
import com.smashflow.backend.modules.chatbot.dto.response.ChatbotResponse;
import com.smashflow.backend.modules.chatbot.dto.response.ChatbotToolTestResponse;
import com.smashflow.backend.modules.chatbot.prompt.ChatbotSystemPrompt;
import com.smashflow.backend.modules.faq.service.FaqKnowledgeService;
import com.smashflow.backend.modules.chatbot.tool.ChatbotToolDefinitions;
import com.smashflow.backend.modules.chatbot.tool.ChatbotToolDispatcher;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChatbotService {

        private static final int MAX_TOOL_ROUNDS = 3;
        private static final int MAX_OUTPUT_TOKENS = 1024;

        private final ChatbotSupportService supportService;
        private final BookingDraftService bookingDraftService;
        private final ChatModelClient chatModelClient;
        private final FaqKnowledgeService faqKnowledgeService;
        private final ChatbotToolDispatcher chatbotToolDispatcher;
        private final ChatbotToolDefinitions chatbotToolDefinitions;

        /**
         * Tạo System Instruction chung cho chatbot.
         * Bao gồm System Prompt, FAQ Knowledge và quy tắc định dạng.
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

                String publishedFaqKnowledge = faqKnowledgeService.getPublishedKnowledge();

                return ChatbotSystemPrompt.TEXT
                                + "\n\n"
                                + formattingRules
                                + "\n\n"
                                + "# VERIFIED FAQ KNOWLEDGE FROM DATABASE\n"
                                + publishedFaqKnowledge;
        }

        /**
         * Xây dựng danh sách hội thoại theo hợp đồng trung lập.
         *
         * History hiện tại từ Frontend sử dụng:
         * - user: Tin nhắn khách hàng.
         * - model: Tin nhắn AI.
         */
        private List<ChatModelInputItem> buildConversationInput(
                        String message,
                        List<ChatHistoryMessage> history) {

                List<ChatModelInputItem> input = new ArrayList<>();

                if (history != null) {

                        for (ChatHistoryMessage item : history) {

                                ChatModelInputItem.Role role;

                                if ("user".equalsIgnoreCase(item.role())) {

                                        role = ChatModelInputItem.Role.USER;

                                } else if ("model".equalsIgnoreCase(item.role())
                                                || "assistant".equalsIgnoreCase(item.role())) {

                                        role = ChatModelInputItem.Role.ASSISTANT;

                                } else {

                                        throw new IllegalArgumentException(
                                                        "Unsupported conversation role: " + item.role());
                                }

                                input.add(ChatModelInputItem.message(
                                                role,
                                                item.content()));
                        }
                }

                // Thêm tin nhắn hiện tại của người dùng.
                input.add(ChatModelInputItem.message(
                                ChatModelInputItem.Role.USER,
                                message));

                return input;
        }

        /**
         * Chat thông thường, không sử dụng Function Calling.
         */
        public String chat(
                        String message,
                        List<ChatHistoryMessage> history) {

                ChatModelRequest request = new ChatModelRequest(
                                buildSystemInstruction(),
                                buildConversationInput(message, history),
                                List.of(),
                                null,
                                MAX_OUTPUT_TOKENS);

                ChatModelResponse response = chatModelClient.generate(request);

                if (response.text() == null || response.text().isBlank()) {

                        throw new ChatModelException(
                                        "AI không trả về câu trả lời.");
                }

                return response.text();
        }

        /**
         * Kiểm tra AI có nhận diện và yêu cầu gọi Function hay không.
         *
         * Phương thức này chỉ dùng để debug,
         * không thực thi Function ở Backend.
         */
        public ChatbotToolTestResponse testFunctionCalling(
                        String message,
                        List<ChatHistoryMessage> history) {

                ChatModelRequest request = new ChatModelRequest(
                                buildSystemInstruction(),
                                buildConversationInput(message, history),
                                chatbotToolDefinitions.getTools(),
                                null,
                                MAX_OUTPUT_TOKENS);

                ChatModelResponse response = chatModelClient.generate(request);

                List<ChatbotToolTestResponse.FunctionCallInfo> functionCalls = response.toolCalls()
                                .stream()
                                .map(toolCall -> new ChatbotToolTestResponse.FunctionCallInfo(
                                                toolCall.name(),
                                                toolCall.arguments()))
                                .toList();

                return new ChatbotToolTestResponse(
                                response.text(),
                                functionCalls,
                                response.status());
        }

        /**
         * Chat hoàn chỉnh sử dụng Function Calling.
         *
         * Quy trình:
         * 1. Gửi câu hỏi đến AI.
         * 2. Nhận Function Call.
         * 3. Backend thực thi Function.
         * 4. Gửi Function Output về AI.
         * 5. AI tạo câu trả lời cuối cùng.
         *
         * Đồng thời thu thập dữ liệu sân để hiển thị Court Cards.
         */
        public ChatbotResponse chatWithTools(
                        String message,
                        List<ChatHistoryMessage> history) {

                return chatWithTools(message, history, null, null, null);
        }

        public ChatbotResponse chatWithTools(String message, List<ChatHistoryMessage> history,
                        com.smashflow.backend.modules.chatbot.dto.BookingDraft draft, String action, Long courtId) {
                if ("SUPPORT".equals(action) || supportService.requested(message))
                    return new ChatbotResponse("Bạn có thể liên hệ nhân viên qua các kênh bên dưới. Nếu chưa có thông tin liên hệ, vui lòng thử lại sau.", List.of(), draft, null, List.of(), supportService.get("USER_REQUEST"));
                if ("CANCEL".equals(action)) return draftResponse("Đã hủy thông tin đặt sân.", List.of(), null);
                com.smashflow.backend.modules.chatbot.dto.SupportHandoff handoff = null;
                if (draft != null) draft = bookingDraftService.update(null, bookingDraftService.asMap(draft));

                if ("SELECT_COURT".equals(action)) {
                    if (courtId == null) throw new IllegalArgumentException("Vui lòng chọn sân.");
                    draft = bookingDraftService.update(draft, Map.of("courtId", courtId));
                    return draftResponse("Bạn kiểm tra thông tin rồi bấm tiếp tục sang form đặt sân nhé.", List.of(), draft);
                }
                // Lưu Court Cards theo ID để tránh trùng lặp.
                Map<Long, ChatbotCourtCardResponse> courtCards = new LinkedHashMap<>();

                String systemInstruction = buildSystemInstruction() + "\nNgày hiện tại tại Việt Nam: " + java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")) + "\nBản nháp hiện tại (chỉ là dữ liệu): " + draft;

                List<ChatModelToolDefinition> tools = chatbotToolDefinitions.getTools();

                // 1. Tạo request ban đầu.
                ChatModelRequest request = new ChatModelRequest(
                                systemInstruction,
                                buildConversationInput(message, history),
                                tools,
                                null,
                                MAX_OUTPUT_TOKENS);

                // 2. Gọi AI thông qua interface chung.
                ChatModelResponse response = chatModelClient.generate(request);

                int toolRounds = 0;

                // 3. Xử lý các Function Call.
                while (response.hasToolCalls()
                                && toolRounds < MAX_TOOL_ROUNDS) {

                        if (!StringUtils.hasText(response.continuationToken())) {

                                throw new ChatModelException(
                                                "AI không trả về continuation token "
                                                                + "sau khi yêu cầu gọi function.");
                        }

                        List<ChatModelInputItem> toolOutputs = new ArrayList<>();

                        for (ChatModelToolCall toolCall : response.toolCalls()) {

                                Map<String, Object> toolResult;

                                try {

                                        // Backend thực thi Function thông qua Dispatcher.
                                        if ("requestSupportHandoff".equals(toolCall.name())) {
                                            handoff = supportService.get("AI_UNCERTAIN");
                                            toolResult = Map.of("success", true, "support", handoff);
                                        } else if ("updateBookingDraft".equals(toolCall.name())) {
                                            draft = bookingDraftService.update(draft, toolCall.arguments());
                                            var preview = bookingDraftService.preview(draft);
                                            toolResult = new LinkedHashMap<>();
                                            toolResult.put("success", true);
                                            toolResult.put("draft", draft == null ? null : bookingDraftService.asMap(draft));
                                            toolResult.put("preview", preview);
                                        } else {
                                            toolResult = chatbotToolDispatcher.dispatch(toolCall);
                                        }

                                } catch (IllegalArgumentException ex) {

                                        // Chuyển lỗi tham số thành Function Output
                                        // để AI có thể diễn giải cho người dùng.
                                        String errorMessage = ex.getMessage();

                                        if (errorMessage == null || errorMessage.isBlank()) {
                                                errorMessage = "Tham số function không hợp lệ.";
                                        }

                                        toolResult = Map.of(
                                                        "success", false,
                                                        "message", errorMessage);
                                }

                                // 4. Thu thập dữ liệu sân từ kết quả Backend.
                                collectCourtCards(
                                                toolCall.name(),
                                                toolCall.arguments(),
                                                toolResult,
                                                courtCards);

                                // 5. Đóng gói kết quả theo hợp đồng trung lập.
                                toolOutputs.add(
                                                ChatModelInputItem.toolResult(
                                                                toolCall.callId(),
                                                                toolCall.name(),
                                                                toolResult));
                        }

                        // 6. Gửi Function Output về AI.
                        // Tiếp tục response trước bằng continuationToken.
                        ChatModelRequest nextRequest = new ChatModelRequest(
                                        systemInstruction,
                                        toolOutputs,
                                        tools,
                                        response.continuationToken(),
                                        MAX_OUTPUT_TOKENS);

                        response = chatModelClient.generate(nextRequest);

                        toolRounds++;
                }

                // 7. Kiểm tra giới hạn vòng Function Calling.
                if (response.hasToolCalls()) {

                        return draftResponse("Mình chưa thể hoàn tất yêu cầu này. Bạn thử hỏi lại với thông tin cụ thể hơn nhé.",
                                List.copyOf(courtCards.values()), draft).withSupport(handoff);
                }

                // 8. Lấy câu trả lời cuối cùng.
                String reply = response.text();

                if (reply == null || reply.isBlank()) {

                        throw new ChatModelException(
                                        "AI không trả về câu trả lời.");
                }

                // 9. Trả câu trả lời và Court Cards.
                return draftResponse(reply, List.copyOf(courtCards.values()), draft).withSupport(handoff);
        }

        private ChatbotResponse draftResponse(String reply, List<ChatbotCourtCardResponse> courts,
                com.smashflow.backend.modules.chatbot.dto.BookingDraft draft) {
            var preview = bookingDraftService.preview(draft);
            return new ChatbotResponse(reply, courts, draft, preview,
                draft == null ? List.of() : preview.status().equals("READY") ? List.of("CONTINUE", "CANCEL") : List.of("CANCEL"), null);
        }
        /**
         * Thu thập dữ liệu sân từ kết quả Function.
         *
         * searchActiveCourts:
         * - Lấy danh sách từ key "courts".
         *
         * findAvailableCourts:
         * - Lấy danh sách từ key "availableCourts".
         */
        private void collectCourtCards(
                        String functionName,
                        Map<String, Object> functionArgs,
                        Map<String, Object> toolResult,
                        Map<Long, ChatbotCourtCardResponse> courtCards) {

                if (toolResult == null
                                || !Boolean.TRUE.equals(toolResult.get("success"))) {

                        return;
                }

                boolean availabilitySearch = "findAvailableCourts".equals(functionName);

                String listKey;

                if ("searchActiveCourts".equals(functionName)) {

                        listKey = "courts";

                } else if (availabilitySearch) {

                        listKey = "availableCourts";

                } else {

                        return;
                }

                Object rawCourts = toolResult.get(listKey);

                if (!(rawCourts instanceof List<?> courts)) {
                        return;
                }

                Map<String, Object> args = functionArgs == null ? Map.of() : functionArgs;

                for (Object item : courts) {

                        if (!(item instanceof Map<?, ?> court)) {
                                continue;
                        }

                        Long id = toLong(firstNonNull(
                                        court.get("courtId"),
                                        court.get("id")));

                        if (id == null) {
                                continue;
                        }

                        // Lấy ngày từ dữ liệu Backend hoặc Function Arguments.
                        LocalDate date = toLocalDate(firstNonNull(
                                        court.get("date"),
                                        toolResult.get("date"),
                                        args.get("date")));

                        LocalTime startTime = toLocalTime(firstNonNull(
                                        court.get("startTime"),
                                        toolResult.get("startTime"),
                                        args.get("startTime")));

                        LocalTime endTime = toLocalTime(firstNonNull(
                                        court.get("endTime"),
                                        toolResult.get("endTime"),
                                        args.get("endTime")));

                        BigDecimal totalPrice = toBigDecimal(firstNonNull(
                                        court.get("totalPrice"),
                                        toolResult.get("totalPrice")));

                        String currency = toStringValue(firstNonNull(
                                        court.get("currency"),
                                        toolResult.get("currency")));

                        String status = toStringValue(
                                        court.get("status"));

                        // Hai function hiện tại chỉ trả về sân ACTIVE.
                        if (status == null) {
                                status = "ACTIVE";
                        }

                        ChatbotCourtCardResponse card = new ChatbotCourtCardResponse(
                                        id,
                                        toStringValue(court.get("name")),
                                        toStringValue(firstNonNull(
                                                        court.get("courtType"),
                                                        toolResult.get("courtType"))),
                                        toStringValue(court.get("imageUrl")),
                                        toStringValue(court.get("description")),
                                        status,
                                        toBigDecimal(court.get("priceNormalHour")),
                                        toBigDecimal(court.get("pricePeakHour")),
                                        availabilitySearch ? Boolean.TRUE : null,
                                        date,
                                        startTime,
                                        endTime,
                                        totalPrice,
                                        currency);

                        ChatbotCourtCardResponse existing = courtCards.get(id);

                        // Không ghi đè card đã có lịch trống
                        // bằng card chỉ chứa thông tin sân cơ bản.
                        if (existing != null
                                        && existing.available() != null
                                        && card.available() == null) {

                                continue;
                        }

                        courtCards.put(id, card);
                }
        }

        // =========================
        // Helper methods
        // =========================

        private Object firstNonNull(Object... values) {

                for (Object value : values) {

                        if (value != null) {
                                return value;
                        }
                }

                return null;
        }

        private String toStringValue(Object value) {
                return value == null ? null : value.toString();
        }

        private Long toLong(Object value) {

                if (value == null) {
                        return null;
                }

                try {

                        if (value instanceof Number number) {
                                return number.longValue();
                        }

                        return Long.valueOf(value.toString());

                } catch (NumberFormatException ex) {

                        return null;
                }
        }

        private BigDecimal toBigDecimal(Object value) {

                if (value == null) {
                        return null;
                }

                try {

                        return value instanceof BigDecimal decimal
                                        ? decimal
                                        : new BigDecimal(value.toString());

                } catch (NumberFormatException ex) {

                        return null;
                }
        }

        private LocalDate toLocalDate(Object value) {

                if (value == null) {
                        return null;
                }

                try {

                        return value instanceof LocalDate date
                                        ? date
                                        : LocalDate.parse(value.toString());

                } catch (DateTimeParseException ex) {

                        return null;
                }
        }

        private LocalTime toLocalTime(Object value) {

                if (value == null) {
                        return null;
                }

                try {

                        return value instanceof LocalTime time
                                        ? time
                                        : LocalTime.parse(value.toString());

                } catch (DateTimeParseException ex) {

                        return null;
                }
        }
}

package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.smashflow.backend.modules.booking.recurring.service.RecurringBookingService;
import com.smashflow.backend.modules.chatbot.ai.ChatModelClient;
import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelInputItem;
import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelRequest;
import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelResponse;
import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelToolCall;
import com.smashflow.backend.modules.chatbot.dto.SupportHandoff;
import com.smashflow.backend.modules.chatbot.dto.response.ChatbotResponse;
import com.smashflow.backend.modules.chatbot.service.BookingDraftService;
import com.smashflow.backend.modules.chatbot.service.ChatbotService;
import com.smashflow.backend.modules.chatbot.service.ChatbotSupportService;
import com.smashflow.backend.modules.chatbot.tool.ChatbotCatalogService;
import com.smashflow.backend.modules.chatbot.tool.ChatbotToolDefinitions;
import com.smashflow.backend.modules.chatbot.tool.ChatbotToolDispatcher;
import com.smashflow.backend.modules.chatbot.tool.ChatbotToolService;
import com.smashflow.backend.modules.faq.service.FaqKnowledgeService;

/**
 * UF29.1 ChatbotService.chatWithTools(message, history);
 * UF29.2 ChatbotSupportService.get(reason);
 * UF29.3 ChatbotService.chatWithTools(message, history, draft, action, courtId).
 */
class ChatbotSupportHandoffTest {

    private final ChatModelClient ai = mock(ChatModelClient.class);
    private final FaqKnowledgeService faq = mock(FaqKnowledgeService.class);
    private final ChatbotToolService tools = mock(ChatbotToolService.class);
    private final ChatbotSupportService support = new ChatbotSupportService("support@example.com", "0900188XXX");
    private final ChatbotService chatbot = new ChatbotService(support,
            new BookingDraftService(tools, mock(RecurringBookingService.class)), ai, faq,
            new ChatbotToolDispatcher(tools, mock(ChatbotCatalogService.class)), new ChatbotToolDefinitions());

    @Test
    @DisplayName("UF29.1-UTCID01: Khách yêu cầu gặp nhân viên thì trả handoff, không gọi AI")
    void chat_explicitSupport() {
        ChatbotResponse res = chatbot.chatWithTools("Tôi muốn gặp nhân viên hỗ trợ", List.of());

        assertEquals("USER_REQUEST", res.supportHandoff().reason());
        assertEquals("support@example.com", res.supportHandoff().email());
        assertNull(res.supportHandoff().phone());
        verifyNoInteractions(ai, faq, tools);
    }

    @Test
    @DisplayName("UF29.1-UTCID02: AI không đủ thông tin thì chuyển nhân viên")
    void chat_unknownAnswer() {
        when(faq.getPublishedKnowledge()).thenReturn("FAQ");
        when(ai.generate(any())).thenReturn(
                new ChatModelResponse("r1", null,
                        List.of(new ChatModelToolCall("call-1", "requestSupportHandoff", Map.of())), "completed"),
                new ChatModelResponse("r2", "Mình chưa có thông tin chính thức.", List.of(), "completed"));

        ChatbotResponse res = chatbot.chatWithTools("Câu hỏi ngoài FAQ", List.of());

        assertEquals("AI_UNCERTAIN", res.supportHandoff().reason());
        verifyNoInteractions(tools);
    }

    @Test
    @DisplayName("UF29.2-UTCID01: Email/số điện thoại hỗ trợ không hợp lệ thì UNAVAILABLE")
    void get_invalidContact() {
        SupportHandoff h = new ChatbotSupportService("bad\nemail", "xxx").get("TEST");

        assertEquals("UNAVAILABLE", h.status());
        assertNull(h.email());
        assertNull(h.phone());
    }

    @Test
    @DisplayName("UF29.3-UTCID01: Kết quả tool được gửi lại cho AI ở lượt gọi tiếp theo")
    void chat_toolResultForwarded() {
        when(faq.getPublishedKnowledge()).thenReturn("FAQ");
        Map<String, Object> args = Map.of("bookingDate",
                LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(2).toString(), "startTime", "17:00", "endTime", "18:00");
        when(ai.generate(any())).thenReturn(
                new ChatModelResponse("r1", null, List.of(new ChatModelToolCall("c1", "updateBookingDraft", args)), "completed"),
                new ChatModelResponse("r2", "Bạn chọn sân nhé.", List.of(), "completed"));

        ChatbotResponse res = chatbot.chatWithTools("Mai 5-6 giờ chiều", List.of(), null, null, null);

        assertEquals("17:00", res.bookingDraft().startTime());
        assertEquals(List.of("courtId"), res.bookingPreview().missingFields());
        ArgumentCaptor<ChatModelRequest> captor = ArgumentCaptor.forClass(ChatModelRequest.class);
        verify(ai, times(2)).generate(captor.capture());
        assertEquals("r1", captor.getAllValues().get(1).continuationToken());
        assertEquals(ChatModelInputItem.Type.TOOL_RESULT, captor.getAllValues().get(1).input().get(0).type());
    }
}

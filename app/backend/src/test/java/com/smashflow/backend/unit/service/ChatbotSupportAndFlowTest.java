package com.smashflow.backend.unit.service;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
import java.time.*;
import org.junit.jupiter.api.Test;
import com.smashflow.backend.modules.chatbot.service.*;
import com.smashflow.backend.modules.chatbot.tool.*;
import com.smashflow.backend.modules.chatbot.ai.*;
import com.smashflow.backend.modules.chatbot.ai.dto.*;
import com.smashflow.backend.modules.faq.service.FaqKnowledgeService;
import com.smashflow.backend.modules.booking.recurring.service.RecurringBookingService;

class ChatbotSupportAndFlowTest {
    private final ChatModelClient ai = mock(ChatModelClient.class);
    private final FaqKnowledgeService faq = mock(FaqKnowledgeService.class);
    private final ChatbotToolService tools = mock(ChatbotToolService.class);
    private final ChatbotSupportService support = new ChatbotSupportService("support@example.com", "0900188XXX");
    private final ChatbotService service = new ChatbotService(support,
        new BookingDraftService(tools, mock(RecurringBookingService.class)), ai, faq,
        new ChatbotToolDispatcher(tools, mock(ChatbotCatalogService.class)), new ChatbotToolDefinitions());

    @Test void explicitSupportDoesNotCallAiAndInvalidPhoneNeverBecomesCta() {
        var response = service.chatWithTools("Tôi muốn gặp nhân viên", List.of());
        assertThat(response.supportHandoff().email()).isEqualTo("support@example.com");
        assertThat(response.supportHandoff().phone()).isNull();
        assertThat(new ChatbotSupportService("bad\nemail", "xxx").get("TEST").status()).isEqualTo("UNAVAILABLE");
        verifyNoInteractions(ai, faq, tools);
    }
    @Test void unknownKnowledgeReturnsStructuredHandoff() {
        when(faq.getPublishedKnowledge()).thenReturn("FAQ");
        when(ai.generate(any())).thenReturn(
            new ChatModelResponse("response-1", null, List.of(new ChatModelToolCall("call-1", "requestSupportHandoff", Map.of())), "completed"),
            new ChatModelResponse("response-2", "Mình chưa có thông tin chính thức.", List.of(), "completed"));
        assertThat(service.chatWithTools("Một câu hỏi ngoài FAQ", List.of()).supportHandoff().reason()).isEqualTo("AI_UNCERTAIN");
        verifyNoInteractions(tools);
    }
    @Test void realOrchestratorCollectsTypedDraftAndSendsToolOutputBack() {
        when(faq.getPublishedKnowledge()).thenReturn("FAQ");
        var args = Map.<String,Object>of("bookingDate", LocalDate.now().plusDays(2).toString(), "startTime", "17:00", "endTime", "18:00");
        when(ai.generate(any())).thenReturn(
            new ChatModelResponse("r1", null, List.of(new ChatModelToolCall("c1", "updateBookingDraft", args)), "completed"),
            new ChatModelResponse("r2", "Bạn chọn sân nhé.", List.of(), "completed"));
        var result = service.chatWithTools("Mai 5-6 giờ chiều", List.of());
        assertThat(result.bookingDraft().startTime()).isEqualTo("17:00");
        assertThat(result.bookingPreview().missingFields()).containsExactly("courtId");
        var captor = org.mockito.ArgumentCaptor.forClass(ChatModelRequest.class);
        verify(ai, times(2)).generate(captor.capture());
        assertThat(captor.getAllValues().get(1).continuationToken()).isEqualTo("r1");
        assertThat(captor.getAllValues().get(1).input().getFirst().type()).isEqualTo(ChatModelInputItem.Type.TOOL_RESULT);
        verifyNoInteractions(tools);
    }
}

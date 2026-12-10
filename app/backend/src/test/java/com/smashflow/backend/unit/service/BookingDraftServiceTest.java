package com.smashflow.backend.unit.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import com.smashflow.backend.modules.chatbot.service.BookingDraftService;
import com.smashflow.backend.modules.chatbot.tool.ChatbotToolService;

class BookingDraftServiceTest {
    private final ChatbotToolService tools = mock(ChatbotToolService.class);
    private final BookingDraftService service = new BookingDraftService(tools, mock(com.smashflow.backend.modules.booking.recurring.service.RecurringBookingService.class));
    private final String date = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(2).toString();

    @Test void collectsAcrossTurnsAndReportsMissingCourt() {
        var draft = service.update(null, Map.of("bookingDate", date, "startTime", "17:00"));
        draft = service.update(draft, Map.of("endTime", "18:00"));
        assertThat(draft.startTime()).isEqualTo("17:00");
        assertThat(service.preview(draft).missingFields()).containsExactly("courtId");
        verifyNoInteractions(tools);
    }
    @Test void readyRequiresSelectedCourtInFreshResults() {
        var draft = service.update(null, Map.of("courtId", 2, "bookingDate", date, "startTime", "17:00", "endTime", "18:00"));
        when(tools.findAvailableCourts(any(), isNull(), any(), any())).thenReturn(Map.of("availableCourts", List.of(Map.of("courtId", 1L))));
        assertThat(service.preview(draft).status()).isEqualTo("CONFLICT");
        when(tools.findAvailableCourts(any(), isNull(), any(), any())).thenReturn(Map.of("availableCourts", List.of(Map.of("courtId", 2L, "totalPrice", 72000))));
        assertThat(service.preview(draft).status()).isEqualTo("READY");
    }
    @Test void rejectsInvalidTimesAndAllowsCancellation() {
        assertThatThrownBy(() -> service.update(null, Map.of("startTime", "17:15"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.update(null, Map.of("startTime", "18:00", "endTime", "17:00"))).isInstanceOf(IllegalArgumentException.class);
        assertThat(service.update(null, Map.of("cancel", true))).isNull();
    }
}

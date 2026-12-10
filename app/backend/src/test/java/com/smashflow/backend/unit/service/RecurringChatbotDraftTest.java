package com.smashflow.backend.unit.service;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.*;
import java.time.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import com.smashflow.backend.modules.chatbot.service.BookingDraftService;
import com.smashflow.backend.modules.chatbot.tool.ChatbotToolService;
import com.smashflow.backend.modules.booking.recurring.service.RecurringBookingService;
import com.smashflow.backend.modules.booking.recurring.dto.response.*;

class RecurringChatbotDraftTest {
    private final RecurringBookingService recurring = mock(RecurringBookingService.class);
    private final BookingDraftService service = new BookingDraftService(mock(ChatbotToolService.class), recurring);
    private final String from = LocalDate.now().plusDays(2).toString();
    private final String to = LocalDate.now().plusDays(32).toString();
    private Map<String,Object> fields() { return Map.of("type", "RECURRING", "courtId", 2, "startDate", from,
            "endDate", to, "startTime", "17:00", "endTime", "18:00", "daysOfWeek", List.of("MON", "WES")); }
    @Test void previewsExistingBusinessServiceAndInvalidatesOnEdit() {
        var draft = service.update(null, fields());
        when(recurring.previewRecurringBooking(any())).thenReturn(new RecurringBookingPreviewResponse(List.of(), 8, BigDecimal.TEN, BigDecimal.valueOf(500000)));
        assertThat(service.preview(draft).status()).isEqualTo("READY");
        var conflict = new SingleConflictResponse(LocalDate.parse(from), "MONDAY", LocalTime.of(17,0), LocalTime.of(18,0));
        when(recurring.previewRecurringBooking(any())).thenReturn(new RecurringBookingPreviewResponse(List.of(conflict), 8, BigDecimal.TEN, BigDecimal.valueOf(500000)));
        draft = service.update(draft, Map.of("courtId", 3));
        assertThat(service.preview(draft).status()).isEqualTo("CONFLICT");
        verify(recurring, times(2)).previewRecurringBooking(any());
        verifyNoMoreInteractions(recurring);
    }
    @Test void switchingTypeResetsOldDatesAndNoSessionsCannotBeReady() {
        assertThatThrownBy(() -> service.update(null, Map.of("bookingDate", "bad-date"))).isInstanceOf(IllegalArgumentException.class);
        var draft = service.update(null, fields());
        assertThat(service.update(draft, Map.of("type", "SINGLE")).courtId()).isNull();
        when(recurring.previewRecurringBooking(any())).thenReturn(new RecurringBookingPreviewResponse(List.of(), 0, BigDecimal.ZERO, BigDecimal.ZERO));
        assertThat(service.preview(draft).status()).isEqualTo("CONFLICT");
    }
}

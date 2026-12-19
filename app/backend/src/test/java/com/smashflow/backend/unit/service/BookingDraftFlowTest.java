package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.smashflow.backend.modules.booking.recurring.dto.response.RecurringBookingPreviewResponse;
import com.smashflow.backend.modules.booking.recurring.dto.response.SingleConflictResponse;
import com.smashflow.backend.modules.booking.recurring.service.RecurringBookingService;
import com.smashflow.backend.modules.chatbot.dto.BookingDraft;
import com.smashflow.backend.modules.chatbot.dto.BookingPreview;
import com.smashflow.backend.modules.chatbot.service.BookingDraftService;
import com.smashflow.backend.modules.chatbot.tool.ChatbotToolService;

/** UF27.1 update, UF27.2 preview – BookingDraftService. */
class BookingDraftFlowTest {

    private final ChatbotToolService tools = mock(ChatbotToolService.class);
    private final RecurringBookingService recurring = mock(RecurringBookingService.class);
    private final BookingDraftService service = new BookingDraftService(tools, recurring);

    private final String date = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(2).toString();

    private BookingDraft singleDraft(Long courtId) {
        return new BookingDraft("SINGLE", courtId, date, "17:00", "18:00", null, null, List.of());
    }

    // ===================== UF27.1 update =====================

    @Test
    @DisplayName("UF27.1-UTCID01: Gom thông tin qua nhiều lượt chat, giữ trường cũ")
    void update_collectsAcrossTurns() {
        BookingDraft draft = service.update(null, Map.of("bookingDate", date, "startTime", "17:00"));
        draft = service.update(draft, Map.of("endTime", "18:00"));

        assertEquals("SINGLE", draft.type());
        assertEquals(date, draft.bookingDate());
        assertEquals("17:00", draft.startTime());
        assertEquals("18:00", draft.endTime());
    }

    @Test
    @DisplayName("UF27.1-UTCID02: Giờ không theo mốc 30 phút")
    void update_invalidHalfHour() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.update(null, Map.of("startTime", "18:15")));
        assertEquals("Giờ phải theo mốc 30 phút.", ex.getMessage());
    }

    @Test
    @DisplayName("UF27.1-UTCID03: Loại booking không hợp lệ")
    void update_invalidType() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.update(null, Map.of("type", "XYZ")));
        assertEquals("Loại booking không hợp lệ.", ex.getMessage());
    }

    @Test
    @DisplayName("UF27.1-UTCID04: Khách hủy thao tác đặt sân")
    void update_cancel() {
        assertNull(service.update(singleDraft(1L), Map.of("cancel", true)));
    }

    @Test
    @DisplayName("UF27.1-UTCID05: Ngày sai định dạng")
    void update_invalidDateFormat() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.update(null, Map.of("bookingDate", "2027-13-45")));
        assertEquals("Ngày hoặc giờ không đúng định dạng (YYYY-MM-DD, HH:mm).", ex.getMessage());
    }

    // ===================== UF27.2 preview =====================

    @Test
    @DisplayName("UF27.2-UTCID01: Thiếu sân thì trạng thái COLLECTING")
    void preview_missingCourt() {
        BookingPreview p = service.preview(singleDraft(null));

        assertEquals("COLLECTING", p.status());
        assertEquals(List.of("courtId"), p.missingFields());
        verifyNoInteractions(tools);
    }

    @Test
    @DisplayName("UF27.2-UTCID02: Sân đã chọn không còn trong danh sách trống mới nhất")
    void preview_courtNoLongerAvailable() {
        when(tools.findAvailableCourts(any(), isNull(), any(), any()))
                .thenReturn(Map.of("availableCourts", List.of(Map.of("courtId", 1L))));

        BookingPreview p = service.preview(singleDraft(2L));

        assertEquals("CONFLICT", p.status());
        assertTrue(p.details().isEmpty());
    }

    @Test
    @DisplayName("UF27.2-UTCID03: Gói cố định có buổi trùng lịch")
    void preview_recurringConflict() {
        LocalDate from = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(30);
        BookingDraft draft = new BookingDraft("RECURRING", 1L, null, "17:00", "18:00",
                from.toString(), from.plusDays(27).toString(), List.of("MON"));
        when(recurring.previewRecurringBooking(any())).thenReturn(new RecurringBookingPreviewResponse(
                List.of(new SingleConflictResponse(from.plusDays(7), "MONDAY", LocalTime.of(17, 0), LocalTime.of(18, 0))),
                4, BigDecimal.ZERO, new BigDecimal("400000")));

        BookingPreview p = service.preview(draft);

        assertEquals("CONFLICT", p.status());
        assertEquals(1, ((List<?>) p.details().get("conflicts")).size());
    }

    @Test
    @DisplayName("UF27.2-UTCID04: Sân đã chọn còn trống thì READY")
    void preview_ready() {
        when(tools.findAvailableCourts(any(), isNull(), any(), any()))
                .thenReturn(Map.of("availableCourts", List.of(Map.of("courtId", 2L, "totalPrice", 72000))));

        BookingPreview p = service.preview(singleDraft(2L));

        assertEquals("READY", p.status());
        assertEquals(72000, p.details().get("totalPrice"));
    }
}

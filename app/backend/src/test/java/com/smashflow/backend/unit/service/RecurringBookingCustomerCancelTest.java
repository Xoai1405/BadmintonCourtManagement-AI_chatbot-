package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.smashflow.backend.common.exception.ResourceNotFoundException;
import com.smashflow.backend.modules.booking.recurring.model.RecurringBooking;
import com.smashflow.backend.modules.booking.recurring.model.enums.RecurBookingStatus;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;
import com.smashflow.backend.unit.support.RecurringManagementTestBase;
import com.smashflow.backend.unit.support.UnitFixtures;

/** UF20 – RecurringBookingManagementService.cancelMyRecurringBooking(Long, Long, String). */
class RecurringBookingCustomerCancelTest extends RecurringManagementTestBase {

    private Booking unpaid(Long id, int plusDays) {
        return session(id, plusDays, BookingStatus.PENDING, PaymentStatus.UNPAID);
    }

    private void assertNothingChanged(RecurringBooking r, Booking... sessions) {
        assertEquals(RecurBookingStatus.ACTIVE, r.getStatus());
        for (Booking s : sessions) {
            assertNotEquals(BookingStatus.CANCELLED, s.getBookingStatus());
        }
        verify(bookingRepo, never()).saveAll(any());
        verify(recurringRepo, never()).save(any());
    }

    @Test
    @DisplayName("UF20-UTCID01: Khách hủy gói chưa thanh toán")
    void cancelMyPackage_success() {
        Booking s1 = unpaid(11L, 2);
        Booking s2 = unpaid(12L, 9);
        RecurringBooking r = pkg(RecurBookingStatus.ACTIVE, s1, s2);

        service.cancelMyRecurringBooking(1L, 7L, "Đổi kế hoạch");

        assertEquals(BookingStatus.CANCELLED, s1.getBookingStatus());
        assertEquals(BookingStatus.CANCELLED, s2.getBookingStatus());
        assertEquals(RecurBookingStatus.CANCELLED, r.getStatus());
        assertEquals("Đổi kế hoạch", r.getCancelReason());
        assertNotNull(r.getCancelledAt());
        verify(notificationService).sendRecurringBookingCancelledByCustomer(eq(r), anyList());
    }

    @Test
    @DisplayName("UF20-UTCID02: Gói không thuộc khách")
    void cancelMyPackage_wrongOwner() {
        Booking s1 = unpaid(11L, 2);
        RecurringBooking r = pkg(RecurBookingStatus.ACTIVE, s1);

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> service.cancelMyRecurringBooking(1L, 404L, "Đổi kế hoạch"));
        assertEquals("Không tìm thấy gói lịch cố định", ex.getMessage());
        assertNothingChanged(r, s1);
    }

    @Test
    @DisplayName("UF20-UTCID03: Lý do hủy để trống")
    void cancelMyPackage_blankReason() {
        Booking s1 = unpaid(11L, 2);
        RecurringBooking r = pkg(RecurBookingStatus.ACTIVE, s1);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.cancelMyRecurringBooking(1L, 7L, "   "));
        assertEquals("Vui lòng nhập lý do hủy gói", ex.getMessage());
        assertNothingChanged(r, s1);
    }

    @Test
    @DisplayName("UF20-UTCID04: Có buổi đã thanh toán thì từ chối toàn bộ")
    void cancelMyPackage_hasPaidSession() {
        Booking s1 = unpaid(11L, 2);
        Booking s2 = session(12L, 9, BookingStatus.PENDING, PaymentStatus.PAID);
        RecurringBooking r = pkg(RecurBookingStatus.ACTIVE, s1, s2);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.cancelMyRecurringBooking(1L, 7L, "Đổi kế hoạch"));
        assertEquals("Chỉ có thể hủy gói chưa thanh toán còn buổi chưa diễn ra", ex.getMessage());
        assertNothingChanged(r, s1, s2);
    }

    @Test
    @DisplayName("UF20-UTCID05: Một buổi chỉ còn đúng 1 giờ thì từ chối toàn bộ")
    void cancelMyPackage_withinOneHour() {
        LocalDateTime soon = UnitFixtures.now().plusHours(1);
        Booking s1 = unpaid(11L, 0);
        s1.setBookingDate(soon.toLocalDate());
        s1.setStartTime(soon.toLocalTime());
        s1.setEndTime(soon.toLocalTime().plusHours(1));
        Booking s2 = unpaid(12L, 9);
        RecurringBooking r = pkg(RecurBookingStatus.ACTIVE, s1, s2);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.cancelMyRecurringBooking(1L, 7L, "Đổi kế hoạch"));
        assertEquals("Chỉ có thể hủy gói trước giờ chơi ít nhất 1 giờ", ex.getMessage());
        assertNothingChanged(r, s1, s2);
    }

    @Test
    @DisplayName("UF20-UTCID06: Gói không còn ACTIVE")
    void cancelMyPackage_notActive() {
        Booking s1 = session(11L, 2, BookingStatus.CANCELLED, PaymentStatus.UNPAID);
        pkg(RecurBookingStatus.CANCELLED, s1);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.cancelMyRecurringBooking(1L, 7L, "Đổi kế hoạch"));
        assertEquals("Chỉ có thể hủy gói đang hoạt động", ex.getMessage());
        verify(recurringRepo, never()).save(any());
    }
}

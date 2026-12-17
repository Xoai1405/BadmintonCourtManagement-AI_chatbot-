package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.smashflow.backend.modules.booking.recurring.dto.response.RecurringBookingDetailResponse;
import com.smashflow.backend.modules.booking.recurring.model.RecurringBooking;
import com.smashflow.backend.modules.booking.recurring.model.enums.RecurBookingStatus;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;
import com.smashflow.backend.unit.support.RecurringManagementTestBase;

/** UF15 – RecurringBookingManagementService.cancelRecurringBooking(Long, String). */
class RecurringBookingStaffCancelTest extends RecurringManagementTestBase {

    @Test
    @DisplayName("UF15-UTCID01: Hủy gói, chỉ buổi PENDING/CONFIRMED bị hủy")
    void cancelByStaff_success() {
        Booking pending = session(11L, 2, BookingStatus.PENDING, PaymentStatus.UNPAID);
        Booking confirmed = session(12L, 9, BookingStatus.CONFIRMED, PaymentStatus.PAID);
        Booking checkedIn = session(13L, 16, BookingStatus.CHECKED_IN, PaymentStatus.PAID);
        Booking completed = session(14L, 23, BookingStatus.COMPLETED, PaymentStatus.SETTLED);
        RecurringBooking r = pkg(RecurBookingStatus.ACTIVE, pending, confirmed, checkedIn, completed);

        RecurringBookingDetailResponse res = service.cancelRecurringBooking(1L, "  Sân bảo trì  ");

        assertEquals(BookingStatus.CANCELLED, pending.getBookingStatus());
        assertEquals(BookingStatus.CANCELLED, confirmed.getBookingStatus());
        assertEquals("Sân bảo trì", confirmed.getCancelReason());
        assertEquals(BookingStatus.CHECKED_IN, checkedIn.getBookingStatus());
        assertEquals(BookingStatus.COMPLETED, completed.getBookingStatus());
        assertEquals(RecurBookingStatus.CANCELLED, r.getStatus());
        assertEquals("Sân bảo trì", r.getCancelReason());
        assertEquals("CANCELLED", res.status());
        verify(bookingRepo).saveAll(anyList());
        verify(recurringRepo).save(r);
        verify(notificationService).sendRecurringBookingCancelledByStaff(eq(r), anyList());
    }

    @Test
    @DisplayName("UF15-UTCID02: Lý do hủy để trống")
    void cancelByStaff_blankReason() {
        Booking pending = session(11L, 2, BookingStatus.PENDING, PaymentStatus.UNPAID);
        RecurringBooking r = pkg(RecurBookingStatus.ACTIVE, pending);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.cancelRecurringBooking(1L, "   "));
        assertEquals("Vui lòng nhập lý do hủy gói", ex.getMessage());
        assertEquals(RecurBookingStatus.ACTIVE, r.getStatus());
        assertEquals(BookingStatus.PENDING, pending.getBookingStatus());
        verify(recurringRepo, never()).save(any());
    }

    @Test
    @DisplayName("UF15-UTCID03: Gói không còn ACTIVE")
    void cancelByStaff_packageNotActive() {
        RecurringBooking r = pkg(RecurBookingStatus.COMPLETED,
                session(11L, 2, BookingStatus.COMPLETED, PaymentStatus.SETTLED));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.cancelRecurringBooking(1L, "Sân bảo trì"));
        assertEquals("Chỉ hủy được gói đang hoạt động", ex.getMessage());
        assertEquals(RecurBookingStatus.COMPLETED, r.getStatus());
        verify(recurringRepo, never()).save(any());
    }

    @Test
    @DisplayName("UF15-UTCID04: Không còn buổi nào hủy được trước check-in")
    void cancelByStaff_noCancellableSession() {
        RecurringBooking r = pkg(RecurBookingStatus.ACTIVE,
                session(11L, 2, BookingStatus.CHECKED_IN, PaymentStatus.PAID),
                session(12L, 9, BookingStatus.COMPLETED, PaymentStatus.SETTLED),
                session(13L, 16, BookingStatus.NO_SHOW, PaymentStatus.SETTLED),
                session(14L, 23, BookingStatus.CANCELLED, PaymentStatus.UNPAID));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.cancelRecurringBooking(1L, "Sân bảo trì"));
        assertEquals("Gói không còn buổi nào có thể hủy trước check-in", ex.getMessage());
        assertEquals(RecurBookingStatus.ACTIVE, r.getStatus());
        verify(bookingRepo, never()).saveAll(any());
    }

    @Test
    @DisplayName("UF15-UTCID05: Gói có buổi đã thanh toán – giữ nguyên thông tin thanh toán (TBD-10)")
    void cancelByStaff_keepsPaymentData() {
        Booking confirmedPaid = session(11L, 2, BookingStatus.CONFIRMED, PaymentStatus.PAID);
        confirmedPaid.setPaymentMethod("BANK_TRANSFER");
        Booking checkedInSettled = session(12L, 9, BookingStatus.CHECKED_IN, PaymentStatus.SETTLED);
        RecurringBooking r = pkg(RecurBookingStatus.ACTIVE, confirmedPaid, checkedInSettled);

        service.cancelRecurringBooking(1L, "Sân bảo trì");

        assertEquals(BookingStatus.CANCELLED, confirmedPaid.getBookingStatus());
        assertEquals(PaymentStatus.PAID, confirmedPaid.getPaymentStatus());
        assertEquals("BANK_TRANSFER", confirmedPaid.getPaymentMethod());
        assertEquals(BookingStatus.CHECKED_IN, checkedInSettled.getBookingStatus());
        assertEquals(PaymentStatus.SETTLED, checkedInSettled.getPaymentStatus());
        assertEquals(RecurBookingStatus.CANCELLED, r.getStatus());
    }
}

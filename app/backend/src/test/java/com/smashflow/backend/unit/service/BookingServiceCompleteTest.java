package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;
import com.smashflow.backend.unit.support.BookingServiceTestBase;

/** UF22 – BookingService.completeBooking(Long). */
class BookingServiceCompleteTest extends BookingServiceTestBase {

    @Test
    @DisplayName("UF22-UTCID01: Hoàn thành booking đã check-in và đã kết toán")
    void complete_success() {
        Booking b = lockedBooking(0, BookingStatus.CHECKED_IN, PaymentStatus.SETTLED);

        var res = bookingService.completeBooking(1L);

        assertEquals(BookingStatus.COMPLETED, b.getBookingStatus());
        assertEquals(BookingStatus.COMPLETED, res.bookingStatus());
        verify(bookingRepo, times(1)).save(b);
    }

    @Test
    @DisplayName("UF22-UTCID02: Booking chưa check-in")
    void complete_notCheckedIn() {
        Booking b = lockedBooking(0, BookingStatus.CONFIRMED, PaymentStatus.PAID);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> bookingService.completeBooking(1L));
        assertEquals("Chỉ hoàn thành được booking đang chơi", ex.getMessage());
        assertEquals(BookingStatus.CONFIRMED, b.getBookingStatus());
        verify(bookingRepo, never()).save(any(Booking.class));
    }

    @Test
    @DisplayName("UF22-UTCID03: Đã check-in nhưng chưa kết toán")
    void complete_notSettled() {
        Booking b = lockedBooking(0, BookingStatus.CHECKED_IN, PaymentStatus.PAID);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> bookingService.completeBooking(1L));
        assertEquals("Vui lòng xác nhận thu đủ tiền trước khi hoàn thành", ex.getMessage());
        assertEquals(BookingStatus.CHECKED_IN, b.getBookingStatus());
        verify(bookingRepo, never()).save(any(Booking.class));
    }
}

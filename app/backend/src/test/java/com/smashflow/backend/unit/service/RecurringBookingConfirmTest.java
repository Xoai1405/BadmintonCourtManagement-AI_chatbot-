package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.smashflow.backend.common.exception.ResourceNotFoundException;
import com.smashflow.backend.modules.booking.recurring.model.RecurringBooking;
import com.smashflow.backend.modules.booking.recurring.model.enums.RecurBookingStatus;
import com.smashflow.backend.modules.booking.single.exception.BookingConflictException;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;
import com.smashflow.backend.unit.support.RecurringManagementTestBase;
import com.smashflow.backend.unit.support.UnitFixtures;

/** UF18 – RecurringBookingManagementService.confirmRecurringBooking(Long, Long). */
class RecurringBookingConfirmTest extends RecurringManagementTestBase {

    private Booking paidPending(Long id, int plusDays) {
        Booking b = session(id, plusDays, BookingStatus.PENDING, PaymentStatus.PAID);
        b.setExpireAt(UnitFixtures.now().plusMinutes(20));
        return b;
    }

    @Test
    @DisplayName("UF18-UTCID01: Xác nhận gói đã thanh toán, các buổi PENDING thành CONFIRMED")
    void confirmPackage_success() {
        Booking s1 = paidPending(11L, 2);
        Booking s2 = paidPending(12L, 9);
        RecurringBooking r = pkg(RecurBookingStatus.ACTIVE, s1, s2);

        service.confirmRecurringBooking(1L, 2L);

        for (Booking s : new Booking[] { s1, s2 }) {
            assertEquals(BookingStatus.CONFIRMED, s.getBookingStatus());
            assertEquals("BANK_TRANSFER", s.getPaymentMethod());
            assertEquals(staff, s.getPaidByStaff());
            assertNull(s.getExpireAt());
        }
        verify(bookingRepo).saveAll(anyList());
        verify(notificationService).sendRecurringBookingConfirmed(eq(r), anyList());
    }

    @Test
    @DisplayName("UF18-UTCID02: Không tìm thấy gói")
    void confirmPackage_notFound() {
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> service.confirmRecurringBooking(404L, 2L));
        assertEquals("Không tìm thấy gói lịch cố định", ex.getMessage());
        verify(bookingRepo, never()).saveAll(any());
    }

    @Test
    @DisplayName("UF18-UTCID03: Có buổi chưa thanh toán")
    void confirmPackage_unpaidSession() {
        Booking s1 = paidPending(11L, 2);
        Booking s2 = session(12L, 9, BookingStatus.PENDING, PaymentStatus.UNPAID);
        pkg(RecurBookingStatus.ACTIVE, s1, s2);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.confirmRecurringBooking(1L, 2L));
        assertEquals("Gói đã được thanh toán trước đó", ex.getMessage());
        assertEquals(BookingStatus.PENDING, s1.getBookingStatus());
        verify(bookingRepo, never()).saveAll(any());
    }

    @Test
    @DisplayName("UF18-UTCID04: Một buổi trùng booking đã xác nhận khác")
    void confirmPackage_conflict() {
        Booking s1 = paidPending(11L, 2);
        Booking s2 = paidPending(12L, 9);
        pkg(RecurBookingStatus.ACTIVE, s1, s2);
        when(bookingRepo.existsOverlapExcluding(anyLong(), eq(s2.getBookingDate()), any(), any(), anyLong(), anyList()))
                .thenReturn(true);

        BookingConflictException ex = assertThrows(BookingConflictException.class,
                () -> service.confirmRecurringBooking(1L, 2L));
        assertEquals("Buổi ngày " + s2.getBookingDate() + " đã có booking khác được xác nhận", ex.getMessage());
        assertEquals(BookingStatus.PENDING, s1.getBookingStatus());
        assertEquals(BookingStatus.PENDING, s2.getBookingStatus());
        verify(notificationService, never()).sendRecurringBookingConfirmed(any(), anyList());
    }

    @Test
    @DisplayName("UF18-UTCID05: Gói không còn ACTIVE")
    void confirmPackage_notActive() {
        pkg(RecurBookingStatus.CANCELLED, paidPending(11L, 2));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.confirmRecurringBooking(1L, 2L));
        assertEquals("Chỉ xác nhận được gói đang hoạt động", ex.getMessage());
    }

    @Test
    @DisplayName("UF18-UTCID06: Gói không còn buổi nào chờ xác nhận")
    void confirmPackage_noPendingSession() {
        Booking s1 = session(11L, 2, BookingStatus.CONFIRMED, PaymentStatus.PAID);
        pkg(RecurBookingStatus.ACTIVE, s1);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.confirmRecurringBooking(1L, 2L));
        assertEquals("Gói không còn buổi nào chờ xác nhận", ex.getMessage());
        verify(bookingRepo, never()).saveAll(any());
    }
}

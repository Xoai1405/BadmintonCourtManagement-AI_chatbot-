package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.smashflow.backend.common.exception.ResourceNotFoundException;
import com.smashflow.backend.modules.booking.recurring.model.enums.RecurBookingStatus;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;
import com.smashflow.backend.unit.support.RecurringManagementTestBase;
import com.smashflow.backend.unit.support.UnitFixtures;

/** UF19 – RecurringBookingManagementService.markPaymentSubmitted(Long, Long). */
class RecurringBookingPaymentTest extends RecurringManagementTestBase {

    private Booking unpaid(Long id, int plusDays) {
        Booking b = session(id, plusDays, BookingStatus.PENDING, PaymentStatus.UNPAID);
        b.setExpireAt(UnitFixtures.now().plusMinutes(5));
        return b;
    }

    @Test
    @DisplayName("UF19-UTCID01: Khách báo đã chuyển khoản cho cả gói")
    void markPackagePaid_success() {
        Booking s1 = unpaid(11L, 2);
        Booking s2 = unpaid(12L, 9);
        pkg(RecurBookingStatus.ACTIVE, s1, s2);
        LocalDateTime before = UnitFixtures.now();

        service.markPaymentSubmitted(1L, 7L);

        for (Booking s : new Booking[] { s1, s2 }) {
            assertEquals(PaymentStatus.PAID, s.getPaymentStatus());
            assertEquals("BANK_TRANSFER", s.getPaymentMethod());
            assertNotNull(s.getPaidAt());
            assertTrue(s.getExpireAt().isAfter(before.plusMinutes(29)));
        }
        verify(bookingRepo).saveAll(anyList());
    }

    @Test
    @DisplayName("UF19-UTCID02: Gói không thuộc khách đang đăng nhập")
    void markPackagePaid_wrongOwner() {
        Booking s1 = unpaid(11L, 2);
        pkg(RecurBookingStatus.ACTIVE, s1);

        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> service.markPaymentSubmitted(1L, 404L));
        assertEquals("Không tìm thấy gói lịch cố định", ex.getMessage());
        assertEquals(PaymentStatus.UNPAID, s1.getPaymentStatus());
    }

    @Test
    @DisplayName("UF19-UTCID03: Có buổi không còn UNPAID")
    void markPackagePaid_sessionAlreadyPaid() {
        Booking s1 = unpaid(11L, 2);
        Booking s2 = unpaid(12L, 9);
        s2.setPaymentStatus(PaymentStatus.PAID);
        pkg(RecurBookingStatus.ACTIVE, s1, s2);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.markPaymentSubmitted(1L, 7L));
        assertEquals("Gói không còn ở trạng thái chờ thanh toán", ex.getMessage());
        assertEquals(PaymentStatus.UNPAID, s1.getPaymentStatus());
        verify(bookingRepo, never()).saveAll(any());
    }

    @Test
    @DisplayName("UF19-UTCID04: Một buổi hết hạn giữ chỗ đúng thời điểm hiện tại")
    void markPackagePaid_expiredAtBoundary() {
        Booking s1 = unpaid(11L, 2);
        Booking s2 = unpaid(12L, 9);
        s2.setExpireAt(UnitFixtures.now());
        pkg(RecurBookingStatus.ACTIVE, s1, s2);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.markPaymentSubmitted(1L, 7L));
        assertEquals("Gói không còn ở trạng thái chờ thanh toán", ex.getMessage());
        assertEquals(PaymentStatus.UNPAID, s1.getPaymentStatus());
        assertEquals(PaymentStatus.UNPAID, s2.getPaymentStatus());
        verify(bookingRepo, never()).saveAll(any());
    }
}

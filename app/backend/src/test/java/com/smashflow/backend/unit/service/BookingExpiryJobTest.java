package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.smashflow.backend.modules.booking.notification.BookingNotificationService;
import com.smashflow.backend.modules.booking.recurring.model.RecurringBooking;
import com.smashflow.backend.modules.booking.recurring.model.enums.RecurBookingStatus;
import com.smashflow.backend.modules.booking.recurring.repository.RecurringBookingRepository;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;
import com.smashflow.backend.modules.booking.single.repository.BookingRepository;
import com.smashflow.backend.modules.booking.single.service.BookingExpiryJob;
import com.smashflow.backend.modules.court.model.Court;
import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.unit.support.UnitFixtures;

/** UF12 – BookingExpiryJob.cancelExpiredPendingBookings(). */
class BookingExpiryJobTest {

    private static final String EXPIRED_REASON = "Tự động hủy do quá hạn thanh toán hoặc xác nhận";

    private final BookingRepository bookingRepo = mock(BookingRepository.class);
    private final RecurringBookingRepository recurringRepo = mock(RecurringBookingRepository.class);
    private final BookingNotificationService notificationService = mock(BookingNotificationService.class);

    private final BookingExpiryJob job = new BookingExpiryJob(bookingRepo, recurringRepo, notificationService);

    private User customer;
    private Court court;

    @BeforeEach
    void setUp() {
        customer = UnitFixtures.customer();
        court = UnitFixtures.court();
    }

    private Booking pending(Long id, int plusDays) {
        Booking b = UnitFixtures.booking(id, customer, court, UnitFixtures.day(plusDays),
                LocalTime.of(20, 0), LocalTime.of(21, 0), BookingStatus.PENDING, PaymentStatus.UNPAID);
        b.setExpireAt(UnitFixtures.now().minusMinutes(1));
        return b;
    }

    @Test
    @DisplayName("UF12-UTCID01: Hủy booking lẻ PENDING đã hết hạn")
    void expiry_cancelsStandaloneBooking() {
        Booking expired = pending(1L, 2);
        when(bookingRepo.findExpiredBookings(eq(BookingStatus.PENDING), any())).thenReturn(List.of(expired));

        job.cancelExpiredPendingBookings();

        assertEquals(BookingStatus.CANCELLED, expired.getBookingStatus());
        assertEquals(EXPIRED_REASON, expired.getCancelReason());
        assertNotNull(expired.getCancelledAt());
        assertNull(expired.getExpireAt());
        verify(notificationService, times(1)).sendBookingExpired(expired);
        verify(recurringRepo, never()).findByIdForUpdate(anyLong());
    }

    @Test
    @DisplayName("UF12-UTCID02: Không có booking hết hạn thì không thay đổi gì")
    void expiry_noExpiredBooking() {
        Booking confirmed = UnitFixtures.booking(2L, customer, court, UnitFixtures.day(2),
                LocalTime.of(20, 0), LocalTime.of(21, 0), BookingStatus.CONFIRMED, PaymentStatus.PAID);
        when(bookingRepo.findExpiredBookings(eq(BookingStatus.PENDING), any())).thenReturn(List.of());

        job.cancelExpiredPendingBookings();

        assertEquals(BookingStatus.CONFIRMED, confirmed.getBookingStatus());
        verify(bookingRepo, times(1)).findExpiredBookings(eq(BookingStatus.PENDING), any());
        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("UF12-UTCID03: Buổi của gói hết hạn thì hủy cả gói, gửi 1 email")
    void expiry_cancelsWholePackage() {
        Booking s1 = pending(11L, 31);
        Booking s2 = pending(12L, 38);
        RecurringBooking recurring = UnitFixtures.recurring(customer, court, RecurBookingStatus.ACTIVE,
                UnitFixtures.day(31), UnitFixtures.day(38), s1, s2);
        when(bookingRepo.findExpiredBookings(eq(BookingStatus.PENDING), any())).thenReturn(List.of(s1, s2));
        when(recurringRepo.findByIdForUpdate(1L)).thenReturn(Optional.of(recurring));

        job.cancelExpiredPendingBookings();

        assertEquals(BookingStatus.CANCELLED, s1.getBookingStatus());
        assertEquals(BookingStatus.CANCELLED, s2.getBookingStatus());
        assertEquals(RecurBookingStatus.CANCELLED, recurring.getStatus());
        assertEquals(EXPIRED_REASON, recurring.getCancelReason());
        assertNotNull(recurring.getCancelledAt());
        verify(notificationService, times(1)).sendRecurringBookingExpired(recurring);
        verify(notificationService, never()).sendBookingExpired(any());
    }

    @Test
    @DisplayName("UF12-UTCID04: Không tìm thấy gói thì bỏ qua")
    void expiry_packageMissing() {
        Booking s1 = pending(11L, 31);
        UnitFixtures.recurring(customer, court, RecurBookingStatus.ACTIVE, UnitFixtures.day(31), UnitFixtures.day(31), s1);
        when(bookingRepo.findExpiredBookings(eq(BookingStatus.PENDING), any())).thenReturn(List.of(s1));
        when(recurringRepo.findByIdForUpdate(1L)).thenReturn(Optional.empty());

        job.cancelExpiredPendingBookings();

        assertEquals(BookingStatus.PENDING, s1.getBookingStatus());
        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("UF12-UTCID05: Gói không còn ACTIVE thì không ghi đè trạng thái")
    void expiry_packageNotActive() {
        Booking s1 = pending(11L, 31);
        RecurringBooking recurring = UnitFixtures.recurring(customer, court, RecurBookingStatus.CANCELLED,
                UnitFixtures.day(31), UnitFixtures.day(31), s1);
        recurring.setCancelReason("Khách hủy");
        when(bookingRepo.findExpiredBookings(eq(BookingStatus.PENDING), any())).thenReturn(List.of(s1));
        when(recurringRepo.findByIdForUpdate(1L)).thenReturn(Optional.of(recurring));

        job.cancelExpiredPendingBookings();

        assertEquals(RecurBookingStatus.CANCELLED, recurring.getStatus());
        assertEquals("Khách hủy", recurring.getCancelReason());
        assertEquals(BookingStatus.PENDING, s1.getBookingStatus());
        verifyNoInteractions(notificationService);
    }
}

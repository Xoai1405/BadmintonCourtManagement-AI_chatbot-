package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.smashflow.backend.modules.booking.recurring.model.enums.RecurBookingStatus;
import com.smashflow.backend.modules.booking.single.dto.request.RescheduleBookingRequest;
import com.smashflow.backend.modules.booking.single.exception.BookingConflictException;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;
import com.smashflow.backend.unit.support.BookingServiceTestBase;
import com.smashflow.backend.unit.support.UnitFixtures;

/** UF21 – BookingService.rescheduleBookingByStaff(Long, RescheduleBookingRequest). */
class BookingServiceStaffRescheduleTest extends BookingServiceTestBase {

    private void assertNotSaved(Booking b, LocalDate date) {
        assertEquals(date, b.getBookingDate());
        assertEquals(LocalTime.of(20, 0), b.getStartTime());
        verify(bookingRepo, never()).save(any(Booking.class));
    }

    @Test
    @DisplayName("UF21-UTCID01: Nhân viên dời booking sang ngày khác, gửi email lịch cũ/mới")
    void rescheduleByStaff_success() {
        Booking b = lockedBooking(2, BookingStatus.CONFIRMED, PaymentStatus.PAID);
        LocalDate oldDate = b.getBookingDate();
        LocalDate newDate = UnitFixtures.day(3);

        var res = bookingService.rescheduleBookingByStaff(1L,
                new RescheduleBookingRequest(newDate, LocalTime.of(20, 30), LocalTime.of(21, 30)));

        assertEquals(newDate, res.bookingDate());
        assertEquals(LocalTime.of(20, 30), res.startTime());
        assertEquals(LocalTime.of(21, 30), res.endTime());
        verify(bookingRepo).save(b);
        verify(notificationService).sendBookingRescheduledByStaff(b, oldDate, LocalTime.of(20, 0), LocalTime.of(21, 0));
    }

    @Test
    @DisplayName("UF21-UTCID02: Booking đã check-in")
    void rescheduleByStaff_checkedIn() {
        Booking b = lockedBooking(2, BookingStatus.CHECKED_IN, PaymentStatus.PAID);

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> bookingService.rescheduleBookingByStaff(1L,
                        new RescheduleBookingRequest(UnitFixtures.day(3), LocalTime.of(20, 30), LocalTime.of(21, 30))));
        assertEquals("Chỉ có thể dời lịch trước khi booking được check-in", ex.getMessage());
        assertNotSaved(b, UnitFixtures.day(2));
    }

    @Test
    @DisplayName("UF21-UTCID03: Giờ chơi cũ chỉ còn đúng 60 phút")
    void rescheduleByStaff_withinOneHour() {
        Booking b = lockedBooking(2, BookingStatus.CONFIRMED, PaymentStatus.PAID);
        LocalDateTime start = UnitFixtures.now().plusMinutes(60);
        b.setBookingDate(start.toLocalDate());
        b.setStartTime(start.toLocalTime());
        b.setEndTime(start.toLocalTime().plusHours(1));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> bookingService.rescheduleBookingByStaff(1L,
                        new RescheduleBookingRequest(UnitFixtures.day(3), LocalTime.of(20, 0), LocalTime.of(21, 0))));
        assertEquals("Chỉ có thể dời lịch trước giờ chơi ít nhất 1 giờ", ex.getMessage());
        verify(bookingRepo, never()).save(any(Booking.class));
    }

    @Test
    @DisplayName("UF21-UTCID04: Buổi của gói dời ra ngoài thời gian áp dụng của gói")
    void rescheduleByStaff_outsidePackageRange() {
        Booking b = lockedBooking(2, BookingStatus.CONFIRMED, PaymentStatus.PAID);
        UnitFixtures.recurring(customer, court, RecurBookingStatus.ACTIVE, UnitFixtures.day(2), UnitFixtures.day(9), b);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> bookingService.rescheduleBookingByStaff(1L,
                        new RescheduleBookingRequest(UnitFixtures.day(10), LocalTime.of(20, 0), LocalTime.of(21, 0))));
        assertEquals("Ngày dời lịch phải nằm trong thời gian áp dụng của gói", ex.getMessage());
        assertNotSaved(b, UnitFixtures.day(2));
    }

    @Test
    @DisplayName("UF21-UTCID05: Khung giờ mới bị trùng booking khác")
    void rescheduleByStaff_conflict() {
        Booking b = lockedBooking(2, BookingStatus.CONFIRMED, PaymentStatus.PAID);
        when(bookingRepo.existsOverlapExcluding(anyLong(), any(), any(), any(), anyLong(), anyList())).thenReturn(true);

        BookingConflictException ex = assertThrows(BookingConflictException.class,
                () -> bookingService.rescheduleBookingByStaff(1L,
                        new RescheduleBookingRequest(UnitFixtures.day(3), LocalTime.of(20, 30), LocalTime.of(21, 30))));
        assertEquals("Khung giờ mới đã có booking khác", ex.getMessage());
        assertNotSaved(b, UnitFixtures.day(2));
        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("UF21-UTCID06: Thời lượng mới khác thời lượng cũ")
    void rescheduleByStaff_differentDuration() {
        Booking b = lockedBooking(2, BookingStatus.CONFIRMED, PaymentStatus.PAID);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> bookingService.rescheduleBookingByStaff(1L,
                        new RescheduleBookingRequest(UnitFixtures.day(3), LocalTime.of(20, 0), LocalTime.of(22, 0))));
        assertEquals("Dời lịch phải giữ nguyên thời lượng buổi", ex.getMessage());
        assertNotSaved(b, UnitFixtures.day(2));
    }
}

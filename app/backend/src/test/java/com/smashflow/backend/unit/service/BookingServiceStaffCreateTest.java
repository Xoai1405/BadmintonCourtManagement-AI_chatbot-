package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.smashflow.backend.common.exception.ResourceNotFoundException;
import com.smashflow.backend.modules.booking.single.exception.BookingConflictException;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;
import com.smashflow.backend.modules.booking.staff.dto.request.StaffCreateBookingRequest;
import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.modules.identity.user.model.enums.Role;
import com.smashflow.backend.modules.identity.user.model.enums.UserStatus;
import com.smashflow.backend.unit.support.BookingServiceTestBase;
import com.smashflow.backend.unit.support.UnitFixtures;

/** UF23 – BookingService.createBookingByStaff(StaffCreateBookingRequest, Long). */
class BookingServiceStaffCreateTest extends BookingServiceTestBase {

    @BeforeEach
    void setUp() {
        when(pricingService.calculateCourtPrice(any(), any(), any())).thenReturn(new BigDecimal("160000"));
    }

    private StaffCreateBookingRequest request(Long customerId, Long courtId) {
        return new StaffCreateBookingRequest(customerId, courtId, UnitFixtures.day(2),
                LocalTime.of(20, 0), LocalTime.of(21, 0), "CASH");
    }

    @Test
    @DisplayName("UF23-UTCID01: Nhân viên tạo booking tại quầy, CONFIRMED/PAID ngay")
    void createByStaff_success() {
        var res = bookingService.createBookingByStaff(request(7L, 1L), 2L);

        assertEquals(BookingStatus.CONFIRMED, res.bookingStatus());
        assertEquals(PaymentStatus.PAID, res.paymentStatus());
        assertEquals("CASH", res.paymentMethod());
        assertEquals(0, new BigDecimal("160000").compareTo(res.totalAmount()));
        assertEquals("Test Staff", res.createdByStaffName());
        assertEquals("Test Staff", res.paidBy());
        assertNull(res.expireAt());
        assertEquals(7L, res.customer().userId());
        verify(bookingRepo, times(1)).save(any(Booking.class));
    }

    @Test
    @DisplayName("UF23-UTCID02: Không tìm thấy nhân viên")
    void createByStaff_staffNotFound() {
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> bookingService.createBookingByStaff(request(7L, 1L), 404L));
        assertEquals("Không tìm thấy nhân viên", ex.getMessage());
        verify(bookingRepo, never()).save(any(Booking.class));
    }

    @Test
    @DisplayName("UF23-UTCID03: customerId trỏ tới tài khoản nhân viên")
    void createByStaff_notCustomerRole() {
        User other = UnitFixtures.staff();
        other.setId(8L);
        other.setRole(Role.STAFF);
        when(userRepo.findById(8L)).thenReturn(Optional.of(other));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> bookingService.createBookingByStaff(request(8L, 1L), 2L));
        assertEquals("Tài khoản được chọn không phải khách hàng", ex.getMessage());
        verify(bookingRepo, never()).save(any(Booking.class));
    }

    @Test
    @DisplayName("UF23-UTCID04: Sân không tồn tại")
    void createByStaff_courtNotFound() {
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> bookingService.createBookingByStaff(request(7L, 404L), 2L));
        assertEquals("Không tìm thấy sân", ex.getMessage());
        verify(bookingRepo, never()).save(any(Booking.class));
    }

    @Test
    @DisplayName("UF23-UTCID05: Không tìm thấy khách hàng")
    void createByStaff_customerNotFound() {
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> bookingService.createBookingByStaff(request(404L, 1L), 2L));
        assertEquals("Không tìm thấy khách hàng", ex.getMessage());
        verify(bookingRepo, never()).save(any(Booking.class));
    }

    @Test
    @DisplayName("UF23-UTCID06: Tài khoản khách đang bị khóa")
    void createByStaff_customerLocked() {
        customer.setStatus(UserStatus.LOCKED);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> bookingService.createBookingByStaff(request(7L, 1L), 2L));
        assertEquals("Tài khoản khách hàng đang bị khóa, không thể đặt sân", ex.getMessage());
        verify(bookingRepo, never()).save(any(Booking.class));
    }

    @Test
    @DisplayName("UF23-UTCID07: Khung giờ đã có booking khác")
    void createByStaff_conflict() {
        when(bookingRepo.existsOverlap(anyLong(), any(), any(), any(), any())).thenReturn(true);

        BookingConflictException ex = assertThrows(BookingConflictException.class,
                () -> bookingService.createBookingByStaff(request(7L, 1L), 2L));
        assertEquals("Khung giờ này đã được đặt", ex.getMessage());
        verify(bookingRepo, never()).save(any(Booking.class));
    }
}

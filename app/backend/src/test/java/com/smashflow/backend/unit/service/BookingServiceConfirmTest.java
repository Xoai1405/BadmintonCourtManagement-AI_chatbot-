
package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.smashflow.backend.common.exception.ResourceNotFoundException;
import com.smashflow.backend.modules.booking.addon.repository.BookingServiceRepository;
import com.smashflow.backend.modules.booking.notification.BookingNotificationService;
import com.smashflow.backend.modules.booking.recurring.model.RecurringBooking;
import com.smashflow.backend.modules.booking.recurring.repository.RecurringBookingRepository;
import com.smashflow.backend.modules.booking.single.exception.BookingConflictException;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;
import com.smashflow.backend.modules.booking.single.repository.BookingRepository;
import com.smashflow.backend.modules.booking.single.service.BookingService;
import com.smashflow.backend.modules.court.model.Court;
import com.smashflow.backend.modules.court.model.enums.CourtType;
import com.smashflow.backend.modules.court.repository.BusinessHourConfigRepository;
import com.smashflow.backend.modules.court.repository.CourtRepository;
import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.modules.identity.user.repository.UserRepository;
import com.smashflow.backend.modules.pricing.service.PricingService;

class BookingServiceConfirmTest {

    private final UserRepository userRepo = mock(UserRepository.class);
    private final CourtRepository courtRepo = mock(CourtRepository.class);
    private final BookingRepository bookingRepo = mock(BookingRepository.class);
    private final BusinessHourConfigRepository businessHourConfigRepo = mock(BusinessHourConfigRepository.class);
    private final PricingService pricingService = mock(PricingService.class);
    private final RecurringBookingRepository recurringBookingRepo = mock(RecurringBookingRepository.class);
    private final BookingServiceRepository bookingServiceRepo = mock(BookingServiceRepository.class);
    private final BookingNotificationService notificationService = mock(BookingNotificationService.class);

    private final BookingService bookingService = new BookingService(
            userRepo,
            courtRepo,
            bookingRepo,
            businessHourConfigRepo,
            pricingService,
            recurringBookingRepo,
            bookingServiceRepo,
            notificationService);

    private Booking booking;
    private User customer;
    private User staff;

    @BeforeEach
    void setUp() {
        customer = new User();
        customer.setId(7L);
        customer.setFullName("Test Customer");
        customer.setPhoneNumber("0900000001");
        customer.setEmail("customer@test.com");

        staff = new User();
        staff.setId(2L);
        staff.setFullName("Test Staff");
        staff.setPhoneNumber("0900000002");
        staff.setEmail("staff@test.com");

        Court court = new Court();
        court.setId(1L);
        court.setName("Court 1");
        court.setCourtType(CourtType.STANDARD_INDOOR);

        booking = new Booking();
        booking.setId(1L);
        booking.setBookingCode("SF-TEST-001");
        booking.setCustomer(customer);
        booking.setCourt(court);

        booking.setBookingDate(LocalDate.of(2027, 1, 2));
        booking.setStartTime(LocalTime.of(20, 0));
        booking.setEndTime(LocalTime.of(21, 0));

        booking.setCourtPrice(new BigDecimal("80000"));
        booking.setServicePrice(BigDecimal.ZERO);
        booking.setTotalAmount(new BigDecimal("80000"));

        booking.setBookingStatus(BookingStatus.PENDING);
        booking.setPaymentStatus(PaymentStatus.PAID);
        booking.setPaymentMethod(null);
        booking.setPaidAt(LocalDateTime.now());
        booking.setExpireAt(LocalDateTime.now().plusMinutes(30));

        when(bookingRepo.findByIdForUpdate(1L))
                .thenReturn(Optional.of(booking));

        when(userRepo.findById(2L))
                .thenReturn(Optional.of(staff));

        when(bookingRepo.existsOverlapExcluding(
                anyLong(), any(), any(), any(), anyLong(), anyList()))
                .thenReturn(false);

        when(bookingRepo.save(any(Booking.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(bookingServiceRepo.findByBooking_IdOrderByIdAsc(1L))
                .thenReturn(List.of());
    }

    // UF04-UTCID01: Xác nhận booking hợp lệ
    @Test
    void confirmBooking_success() {

        var response = bookingService.confirmBooking(1L, 2L);

        assertNotNull(response);

        assertEquals(
                BookingStatus.CONFIRMED,
                booking.getBookingStatus());

        assertEquals(staff, booking.getPaidByStaff());

        assertNull(booking.getExpireAt());

        // Payment method null được mặc định thành BANK_TRANSFER
        assertEquals("BANK_TRANSFER", booking.getPaymentMethod());

        assertEquals(
                BookingStatus.CONFIRMED,
                response.bookingStatus());

        assertEquals(
                "Test Staff",
                response.paidBy());

        verify(bookingRepo, times(1)).save(same(booking));

        verify(notificationService, times(1))
                .sendBookingConfirmed(same(booking));
    }

    // UF04-UTCID02: Không tìm thấy booking
    @Test
    void confirmBooking_rejectsMissingBooking() {

        // Scenario 1: Booking không tồn tại
        when(bookingRepo.findByIdForUpdate(404L))
                .thenReturn(Optional.empty());

        ResourceNotFoundException bookingException = assertThrows(
                ResourceNotFoundException.class,
                () -> bookingService.confirmBooking(404L, 2L));

        assertEquals(
                "Không tìm thấy booking",
                bookingException.getMessage());

        verify(bookingRepo, never()).save(any(Booking.class));
    }

    // UF04-UTCID06: Không tìm thấy nhân viên (tách từ UTCID02)
    @Test
    void confirmBooking_rejectsMissingStaff() {

        when(userRepo.findById(404L))
                .thenReturn(Optional.empty());

        ResourceNotFoundException staffException = assertThrows(
                ResourceNotFoundException.class,
                () -> bookingService.confirmBooking(1L, 404L));

        assertEquals(
                "Không tìm thấy nhân viên",
                staffException.getMessage());

        verify(bookingRepo, never()).save(any(Booking.class));
        verify(notificationService, never())
                .sendBookingConfirmed(any(Booking.class));
    }

    // UF04-UTCID03: Booking thuộc recurring package
    @Test
    void confirmBooking_rejectsRecurringBooking() {

        booking.setRecurringBooking(new RecurringBooking());

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> bookingService.confirmBooking(1L, 2L));

        assertEquals(
                "Buổi thuộc gói lịch cố định, vui lòng xác nhận tại trang chi tiết gói",
                exception.getMessage());

        assertEquals(BookingStatus.PENDING, booking.getBookingStatus());

        verify(bookingRepo, never()).save(any(Booking.class));
        verify(notificationService, never())
                .sendBookingConfirmed(any(Booking.class));
    }

    // UF04-UTCID04: Booking không còn PENDING
    @Test
    void confirmBooking_rejectsNotPendingBooking() {

        // Scenario 1: Booking đã CONFIRMED
        booking.setBookingStatus(BookingStatus.CONFIRMED);

        IllegalStateException statusException = assertThrows(
                IllegalStateException.class,
                () -> bookingService.confirmBooking(1L, 2L));

        assertEquals(
                "Chỉ xác nhận được booking đang chờ xác nhận",
                statusException.getMessage());

        verify(bookingRepo, never()).save(any(Booking.class));
    }

    // UF04-UTCID07: Booking PENDING nhưng chưa thanh toán (tách từ UTCID04)
    @Test
    void confirmBooking_rejectsUnpaidBooking() {

        booking.setBookingStatus(BookingStatus.PENDING);
        booking.setPaymentStatus(PaymentStatus.UNPAID);

        IllegalStateException paymentException = assertThrows(
                IllegalStateException.class,
                () -> bookingService.confirmBooking(1L, 2L));

        assertEquals(
                "Khách chưa xác nhận đã thanh toán",
                paymentException.getMessage());

        verify(bookingRepo, never()).save(any(Booking.class));
        verify(notificationService, never())
                .sendBookingConfirmed(any(Booking.class));
    }

    // UF04-UTCID05: Phát hiện xung đột khi xác nhận
    @Test
    void confirmBooking_rejectsBookingConflict() {

        when(bookingRepo.existsOverlapExcluding(
                anyLong(), any(), any(), any(), anyLong(), anyList()))
                .thenReturn(true);

        BookingConflictException exception = assertThrows(
                BookingConflictException.class,
                () -> bookingService.confirmBooking(1L, 2L));

        assertEquals(
                "Khung giờ này đã có booking khác được xác nhận",
                exception.getMessage());

        assertEquals(BookingStatus.PENDING, booking.getBookingStatus());

        verify(bookingRepo, never()).save(any(Booking.class));
        verify(notificationService, never())
                .sendBookingConfirmed(any(Booking.class));
    }
}

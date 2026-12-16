
package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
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
import com.smashflow.backend.modules.booking.recurring.repository.RecurringBookingRepository;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;
import com.smashflow.backend.modules.booking.single.repository.BookingRepository;
import com.smashflow.backend.modules.booking.single.service.BookingService;
import com.smashflow.backend.modules.booking.staff.dto.response.StaffBookingResponse;
import com.smashflow.backend.modules.court.model.Court;
import com.smashflow.backend.modules.court.model.enums.CourtType;
import com.smashflow.backend.modules.court.repository.BusinessHourConfigRepository;
import com.smashflow.backend.modules.court.repository.CourtRepository;
import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.modules.identity.user.repository.UserRepository;
import com.smashflow.backend.modules.pricing.service.PricingService;

class BookingServiceCheckInTest {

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

    @BeforeEach
    void setUp() {

        User customer = new User();
        customer.setId(7L);
        customer.setFullName("Test Customer");
        customer.setPhoneNumber("0900000001");
        customer.setEmail("customer@test.com");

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

        booking.setBookingStatus(BookingStatus.CONFIRMED);
        booking.setPaymentStatus(PaymentStatus.PAID);
        booking.setPaymentMethod("BANK_TRANSFER");

        booking.setCreatedAt(LocalDateTime.now());
        booking.setPaidAt(LocalDateTime.now());

        when(bookingRepo.findByIdForUpdate(1L))
                .thenReturn(Optional.of(booking));

        when(bookingRepo.save(any(Booking.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(bookingServiceRepo.findByBooking_IdOrderByIdAsc(1L))
                .thenReturn(List.of());
    }

    // UF05-UTCID01: Check-in booking CONFIRMED
    @Test
    void checkInBooking_success() {

        StaffBookingResponse response = bookingService.checkInBooking(1L);

        assertNotNull(response);

        assertEquals(
                BookingStatus.CHECKED_IN,
                booking.getBookingStatus());

        assertEquals(
                BookingStatus.CHECKED_IN,
                response.bookingStatus());

        verify(bookingRepo, times(1)).save(booking);
    }

    // UF05-UTCID02: Không check-in booking PENDING/CANCELLED
    @Test
    void checkInBooking_rejectsInvalidStatus() {

        // Scenario 1: PENDING
        booking.setBookingStatus(BookingStatus.PENDING);

        IllegalStateException pendingException = assertThrows(
                IllegalStateException.class,
                () -> bookingService.checkInBooking(1L));

        assertEquals(
                "Chỉ check-in được booking đã xác nhận",
                pendingException.getMessage());

        assertEquals(
                BookingStatus.PENDING,
                booking.getBookingStatus());

        // Scenario 2: CANCELLED
        booking.setBookingStatus(BookingStatus.CANCELLED);

        IllegalStateException cancelledException = assertThrows(
                IllegalStateException.class,
                () -> bookingService.checkInBooking(1L));

        assertEquals(
                "Chỉ check-in được booking đã xác nhận",
                cancelledException.getMessage());

        assertEquals(
                BookingStatus.CANCELLED,
                booking.getBookingStatus());

        verify(bookingRepo, never()).save(any(Booking.class));
    }

    // UF05-UTCID03: Booking không tồn tại
    @Test
    void checkInBooking_rejectsMissingBooking() {

        when(bookingRepo.findByIdForUpdate(404L))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> bookingService.checkInBooking(404L));

        assertEquals(
                "Không tìm thấy booking",
                exception.getMessage());

        verify(bookingRepo, never()).save(any(Booking.class));
    }
}

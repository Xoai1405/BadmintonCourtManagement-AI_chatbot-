
package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.smashflow.backend.common.exception.ResourceNotFoundException;
import com.smashflow.backend.modules.booking.addon.repository.BookingServiceRepository;
import com.smashflow.backend.modules.booking.notification.BookingNotificationService;
import com.smashflow.backend.modules.booking.recurring.model.RecurringBooking;
import com.smashflow.backend.modules.booking.recurring.repository.RecurringBookingRepository;
import com.smashflow.backend.modules.booking.single.dto.response.BookingResponse;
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

class BookingServicePaymentTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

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

    @BeforeEach
    void setUp() {
        customer = new User();
        customer.setId(7L);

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
        booking.setTotalAmount(new BigDecimal("80000"));

        booking.setBookingStatus(BookingStatus.PENDING);
        booking.setPaymentStatus(PaymentStatus.UNPAID);

        booking.setExpireAt(
                LocalDateTime.now(ZONE).plusMinutes(10));

        when(bookingRepo.findByIdForUpdate(1L))
                .thenReturn(Optional.of(booking));
    }

    // UF03-UTCID01: Thanh toán hợp lệ
    @Test
    void markPaymentSubmitted_success() {

        when(bookingRepo.save(any(Booking.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        BookingResponse response = bookingService.markPaymentSubmitted(1L, 7L);

        assertNotNull(response);

        assertEquals(
                PaymentStatus.PAID,
                booking.getPaymentStatus());

        assertEquals(
                "BANK_TRANSFER",
                booking.getPaymentMethod());

        assertNotNull(booking.getPaidAt());

        assertEquals(
                booking.getPaidAt().plusMinutes(30),
                booking.getExpireAt());

        assertEquals(PaymentStatus.PAID, response.paymentStatus());

        assertEquals(booking.getExpireAt(), response.expireAt());

        verify(bookingRepo, times(1)).save(same(booking));
    }

    // UF03-UTCID02: Sai chủ sở hữu booking
    @Test
    void markPaymentSubmitted_rejectsWrongOwner() {

        ResourceNotFoundException wrongOwner = assertThrows(
                ResourceNotFoundException.class,
                () -> bookingService.markPaymentSubmitted(1L, 404L));

        assertEquals(
                "Không tìm thấy thông tin booking",
                wrongOwner.getMessage());

        verify(bookingRepo, never()).save(any(Booking.class));
    }

    // UF03-UTCID06: Booking thuộc recurring package (tách từ UTCID02)
    @Test
    void markPaymentSubmitted_rejectsRecurringBooking() {

        booking.setRecurringBooking(new RecurringBooking());

        ResourceNotFoundException recurring = assertThrows(
                ResourceNotFoundException.class,
                () -> bookingService.markPaymentSubmitted(1L, 7L));

        assertEquals(
                "Không tìm thấy thông tin booking",
                recurring.getMessage());

        verify(bookingRepo, never()).save(any(Booking.class));
    }

    // UF03-UTCID03: Booking không còn PENDING/UNPAID
    @Test
    void markPaymentSubmitted_rejectsInvalidPaymentState() {

        // Scenario 1: Booking đã CONFIRMED
        booking.setBookingStatus(BookingStatus.CONFIRMED);
        assertInvalidPaymentState();

        // Scenario 2: Booking đã CANCELLED
        booking.setBookingStatus(BookingStatus.CANCELLED);
        assertInvalidPaymentState();

        // Scenario 3: Booking vẫn PENDING nhưng đã PAID
        booking.setBookingStatus(BookingStatus.PENDING);
        booking.setPaymentStatus(PaymentStatus.PAID);
        assertInvalidPaymentState();

        verify(bookingRepo, never()).save(any(Booking.class));
    }

    // UF03-UTCID04: Booking không có expireAt
    @Test
    void markPaymentSubmitted_rejectsNullExpireAt() {

        booking.setExpireAt(null);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> bookingService.markPaymentSubmitted(1L, 7L));

        assertEquals(
                "Booking đã hết hạn giữ chỗ",
                exception.getMessage());

        assertEquals(PaymentStatus.UNPAID, booking.getPaymentStatus());
        assertNull(booking.getPaidAt());

        verify(bookingRepo, never()).save(any(Booking.class));
    }

    // UF03-UTCID05: Booking hết hạn tại thời điểm biên
    @Test
    void markPaymentSubmitted_rejectsExpiredBookingAtBoundary() {

        LocalDateTime boundary = LocalDateTime.now(ZONE);

        booking.setExpireAt(boundary);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> bookingService.markPaymentSubmitted(1L, 7L));

        assertEquals(
                "Booking đã hết hạn giữ chỗ",
                exception.getMessage());

        assertEquals(PaymentStatus.UNPAID, booking.getPaymentStatus());
        assertNull(booking.getPaidAt());

        assertEquals(boundary, booking.getExpireAt());

        verify(bookingRepo, never()).save(any(Booking.class));
    }

    private void assertInvalidPaymentState() {

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> bookingService.markPaymentSubmitted(1L, 7L));

        assertEquals(
                "Booking không còn ở trạng thái chờ thanh toán",
                exception.getMessage());
    }
}

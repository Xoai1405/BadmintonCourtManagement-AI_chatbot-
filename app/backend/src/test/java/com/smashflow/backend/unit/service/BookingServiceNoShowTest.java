
package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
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
import com.smashflow.backend.modules.court.model.Court;
import com.smashflow.backend.modules.court.model.enums.CourtType;
import com.smashflow.backend.modules.court.repository.BusinessHourConfigRepository;
import com.smashflow.backend.modules.court.repository.CourtRepository;
import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.modules.identity.user.repository.UserRepository;
import com.smashflow.backend.modules.pricing.service.PricingService;

class BookingServiceNoShowTest {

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

        booking.setBookingStatus(BookingStatus.CONFIRMED);
        booking.setPaymentStatus(PaymentStatus.PAID);
        booking.setPaymentMethod("BANK_TRANSFER");

        booking.setCourtPrice(new BigDecimal("80000"));
        booking.setServicePrice(BigDecimal.ZERO);
        booking.setTotalAmount(new BigDecimal("80000"));

        when(bookingRepo.findByIdForUpdate(1L))
                .thenReturn(Optional.of(booking));

        when(bookingRepo.save(any(Booking.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(bookingServiceRepo.findByBooking_IdOrderByIdAsc(1L))
                .thenReturn(List.of());
    }

    private void setStartAt(LocalDateTime start) {
        booking.setBookingDate(start.toLocalDate());
        booking.setStartTime(start.toLocalTime());
    }

    // UF06-UTCID01: Đánh dấu NO_SHOW sau 30 phút
    @Test
    void noShowBooking_successAfter30Minutes() {

        LocalDateTime now = LocalDateTime.now(ZONE);
        setStartAt(now.minusMinutes(31));

        var response = bookingService.noShowBooking(1L);

        assertNotNull(response);

        assertEquals(
                BookingStatus.NO_SHOW,
                booking.getBookingStatus());

        assertEquals(
                PaymentStatus.SETTLED,
                booking.getPaymentStatus());

        assertEquals(
                BookingStatus.NO_SHOW,
                response.bookingStatus());

        assertEquals(
                PaymentStatus.SETTLED,
                response.paymentStatus());

        verify(bookingRepo, times(1)).save(booking);
    }

    // UF06-UTCID02: Từ chối trước mốc 30 phút
    @Test
    void noShowBooking_rejectsBefore30Minutes() {

        LocalDateTime now = LocalDateTime.now(ZONE);
        setStartAt(now.minusMinutes(29));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> bookingService.noShowBooking(1L));

        assertEquals(
                "Chỉ đánh dấu bùng lịch sau giờ bắt đầu chơi 30 phút",
                exception.getMessage());

        assertEquals(
                BookingStatus.CONFIRMED,
                booking.getBookingStatus());

        assertEquals(
                PaymentStatus.PAID,
                booking.getPaymentStatus());

        verify(bookingRepo, never()).save(any(Booking.class));
    }

    // UF06-UTCID03: Cho phép tại ngưỡng 30 phút
    @Test
    void noShowBooking_allowsAt30MinutesBoundary() {

        // Lấy thời điểm trước lời gọi và đặt giờ bắt đầu
        // lùi đúng 30 phút so với thời điểm này.
        LocalDateTime boundary = LocalDateTime.now(ZONE);
        setStartAt(boundary.minusMinutes(30));

        var response = bookingService.noShowBooking(1L);

        assertNotNull(response);

        assertEquals(
                BookingStatus.NO_SHOW,
                booking.getBookingStatus());

        assertEquals(
                PaymentStatus.SETTLED,
                booking.getPaymentStatus());

        verify(bookingRepo, times(1)).save(booking);
    }

    // UF06-UTCID04: Từ chối booking không CONFIRMED
    @Test
    void noShowBooking_rejectsInvalidStatuses() {

        BookingStatus[] invalidStatuses = {
                BookingStatus.PENDING,
                BookingStatus.CHECKED_IN,
                BookingStatus.CANCELLED
        };

        for (BookingStatus status : invalidStatuses) {

            booking.setBookingStatus(status);
            booking.setPaymentStatus(PaymentStatus.PAID);

            IllegalStateException exception = assertThrows(
                    IllegalStateException.class,
                    () -> bookingService.noShowBooking(1L));

            assertEquals(
                    "Chỉ đánh dấu bùng lịch cho booking đã xác nhận",
                    exception.getMessage());

            assertEquals(status, booking.getBookingStatus());
            assertEquals(PaymentStatus.PAID, booking.getPaymentStatus());
        }

        verify(bookingRepo, never()).save(any(Booking.class));
    }

    // Kiểm tra thêm ID không tồn tại
    @Test
    void noShowBooking_rejectsMissingBooking() {

        when(bookingRepo.findByIdForUpdate(404L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> bookingService.noShowBooking(404L));

        verify(bookingRepo, never()).save(any(Booking.class));
    }
}

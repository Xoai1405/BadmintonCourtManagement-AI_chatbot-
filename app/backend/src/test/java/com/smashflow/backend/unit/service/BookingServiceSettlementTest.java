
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

class BookingServiceSettlementTest {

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
    private User paidByStaff;

    @BeforeEach
    void setUp() {

        User customer = new User();
        customer.setId(7L);
        customer.setFullName("Test Customer");
        customer.setPhoneNumber("0900000001");
        customer.setEmail("customer@test.com");

        paidByStaff = new User();
        paidByStaff.setId(2L);
        paidByStaff.setFullName("Test Staff");

        Court court = new Court();
        court.setId(1L);
        court.setName("Court 1");
        court.setCourtType(CourtType.STANDARD_INDOOR);

        booking = new Booking();
        booking.setId(1L);
        booking.setBookingCode("SF-TEST-001");
        booking.setCustomer(customer);
        booking.setCourt(court);

        booking.setBookingDate(LocalDate.now().plusDays(2));
        booking.setStartTime(LocalTime.of(20, 0));
        booking.setEndTime(LocalTime.of(21, 0));

        booking.setCourtPrice(new BigDecimal("120000"));
        booking.setServicePrice(new BigDecimal("20000"));
        booking.setTotalAmount(new BigDecimal("140000"));

        booking.setBookingStatus(BookingStatus.CHECKED_IN);
        booking.setPaymentStatus(PaymentStatus.PAID);
        booking.setPaymentMethod("BANK_TRANSFER");

        booking.setPaidAt(LocalDateTime.now().minusMinutes(10));
        booking.setPaidByStaff(paidByStaff);
        booking.setCreatedAt(LocalDateTime.now());

        when(bookingRepo.findByIdForUpdate(1L))
                .thenReturn(Optional.of(booking));

        when(bookingRepo.save(any(Booking.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(bookingServiceRepo.findByBooking_IdOrderByIdAsc(1L))
                .thenReturn(List.of());
    }

    // UF08-UTCID01: Kết toán thành công
    @Test
    void settleBooking_success() {

        LocalDateTime originalPaidAt = booking.getPaidAt();
        String originalPaymentMethod = booking.getPaymentMethod();
        User originalPaidByStaff = booking.getPaidByStaff();

        var response = bookingService.settleBooking(1L);

        assertNotNull(response);

        assertEquals(
                PaymentStatus.SETTLED,
                booking.getPaymentStatus());

        // Không được làm mất thông tin giao dịch
        assertEquals(originalPaidAt, booking.getPaidAt());
        assertEquals(originalPaymentMethod, booking.getPaymentMethod());
        assertSame(originalPaidByStaff, booking.getPaidByStaff());

        assertEquals(
                PaymentStatus.SETTLED,
                response.paymentStatus());

        assertEquals("BANK_TRANSFER", response.paymentMethod());
        assertEquals("Test Staff", response.paidBy());

        verify(bookingRepo, times(1)).save(same(booking));
    }

    // UF08-UTCID02: Booking chưa CHECKED_IN
    @Test
    void settleBooking_rejectsNotCheckedIn() {

        booking.setBookingStatus(BookingStatus.PENDING);

        IllegalStateException pendingException = assertThrows(
                IllegalStateException.class,
                () -> bookingService.settleBooking(1L));

        assertEquals(
                "Chỉ thu tiền khi khách đã check-in",
                pendingException.getMessage());

        booking.setBookingStatus(BookingStatus.CONFIRMED);

        IllegalStateException confirmedException = assertThrows(
                IllegalStateException.class,
                () -> bookingService.settleBooking(1L));

        assertEquals(
                "Chỉ thu tiền khi khách đã check-in",
                confirmedException.getMessage());

        assertEquals(PaymentStatus.PAID, booking.getPaymentStatus());

        verify(bookingRepo, never()).save(any(Booking.class));
    }

    // UF08-UTCID03: Booking CHECKED_IN nhưng UNPAID
    @Test
    void settleBooking_rejectsUnpaidBooking() {

        booking.setBookingStatus(BookingStatus.CHECKED_IN);
        booking.setPaymentStatus(PaymentStatus.UNPAID);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> bookingService.settleBooking(1L));

        assertEquals(
                "Booking chưa thanh toán tiền sân",
                exception.getMessage());

        assertEquals(PaymentStatus.UNPAID, booking.getPaymentStatus());

        verify(bookingRepo, never()).save(any(Booking.class));
    }

    // UF08-UTCID04: Không kết toán lần hai
    @Test
    void settleBooking_rejectsAlreadySettledBooking() {

        booking.setBookingStatus(BookingStatus.CHECKED_IN);
        booking.setPaymentStatus(PaymentStatus.SETTLED);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> bookingService.settleBooking(1L));

        assertEquals(
                "Booking đã được kết toán",
                exception.getMessage());

        verify(bookingRepo, never()).save(any(Booking.class));
    }
}

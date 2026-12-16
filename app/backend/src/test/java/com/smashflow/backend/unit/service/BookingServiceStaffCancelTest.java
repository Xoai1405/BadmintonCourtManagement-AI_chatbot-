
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

class BookingServiceStaffCancelTest {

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
        booking.setServicePrice(BigDecimal.ZERO);
        booking.setTotalAmount(new BigDecimal("120000"));

        booking.setBookingStatus(BookingStatus.PENDING);
        booking.setPaymentStatus(PaymentStatus.UNPAID);

        booking.setCreatedAt(LocalDateTime.now());
        booking.setExpireAt(LocalDateTime.now().plusMinutes(10));

        when(bookingRepo.findByIdForUpdate(1L))
                .thenReturn(Optional.of(booking));

        when(bookingRepo.save(any(Booking.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(bookingServiceRepo.findByBooking_IdOrderByIdAsc(1L))
                .thenReturn(List.of());
    }

    // UF10-UTCID01: Nhân viên hủy booking hợp lệ
    @Test
    void cancelBookingByStaff_success() {

        var response = bookingService.cancelBookingByStaff(
                1L,
                "  Sân bảo trì  ");

        assertNotNull(response);

        assertEquals(
                BookingStatus.CANCELLED,
                booking.getBookingStatus());

        assertEquals("Sân bảo trì", booking.getCancelReason());

        assertEquals(
                "Sân bảo trì",
                response.cancelReason());

        assertNotNull(booking.getCancelledAt());
        assertNull(booking.getExpireAt());

        // PaymentStatus phải giữ nguyên
        assertEquals(PaymentStatus.UNPAID, booking.getPaymentStatus());

        assertEquals(
                BookingStatus.CANCELLED,
                response.bookingStatus());

        verify(bookingRepo, times(1)).save(same(booking));

        verify(notificationService, times(1))
                .sendBookingCancelledByStaff(same(booking));
    }

    // UF10-UTCID02: Thiếu lý do hủy
    @Test
    void cancelBookingByStaff_rejectsBlankReason() {

        // Scenario 1: reason = null
        IllegalArgumentException nullReason = assertThrows(
                IllegalArgumentException.class,
                () -> bookingService.cancelBookingByStaff(1L, null));

        assertEquals(
                "Vui lòng nhập lý do hủy booking",
                nullReason.getMessage());

        // Scenario 2: reason chỉ chứa khoảng trắng
        IllegalArgumentException blankReason = assertThrows(
                IllegalArgumentException.class,
                () -> bookingService.cancelBookingByStaff(1L, "   "));

        assertEquals(
                "Vui lòng nhập lý do hủy booking",
                blankReason.getMessage());

        assertEquals(
                BookingStatus.PENDING,
                booking.getBookingStatus());

        verify(bookingRepo, never()).save(any(Booking.class));

        verify(notificationService, never())
                .sendBookingCancelledByStaff(any(Booking.class));
    }

    // UF10-UTCID03: Không được hủy sau check-in hoặc đã kết thúc
    @Test
    void cancelBookingByStaff_rejectsInvalidStatuses() {

        BookingStatus[] invalidStatuses = {
                BookingStatus.CHECKED_IN,
                BookingStatus.COMPLETED,
                BookingStatus.NO_SHOW,
                BookingStatus.CANCELLED
        };

        for (BookingStatus status : invalidStatuses) {

            booking.setBookingStatus(status);
            booking.setPaymentStatus(PaymentStatus.PAID);

            IllegalStateException exception = assertThrows(
                    IllegalStateException.class,
                    () -> bookingService.cancelBookingByStaff(
                            1L, "Sân bảo trì"));

            assertEquals(
                    "Chỉ có thể hủy booking đang chờ xác nhận hoặc đã xác nhận trước khi check-in",
                    exception.getMessage());

            assertEquals(status, booking.getBookingStatus());
            assertEquals(PaymentStatus.PAID, booking.getPaymentStatus());
        }

        verify(bookingRepo, never()).save(any(Booking.class));

        verify(notificationService, never())
                .sendBookingCancelledByStaff(any(Booking.class));
    }

    // UF10-UTCID04: Giữ nguyên giao dịch khi hủy booking đã thanh toán
    @Test
    void cancelBookingByStaff_preservesPaymentTransaction() {

        booking.setBookingStatus(BookingStatus.CONFIRMED);
        booking.setPaymentStatus(PaymentStatus.PAID);
        booking.setPaymentMethod("BANK_TRANSFER");

        LocalDateTime originalPaidAt = LocalDateTime.now().minusHours(1);

        booking.setPaidAt(originalPaidAt);
        booking.setPaidByStaff(paidByStaff);

        var response = bookingService.cancelBookingByStaff(
                1L,
                "Sân bảo trì");

        assertNotNull(response);

        assertEquals(
                BookingStatus.CANCELLED,
                booking.getBookingStatus());

        // Hủy booking không đồng nghĩa với hoàn tiền
        assertEquals(
                PaymentStatus.PAID,
                booking.getPaymentStatus());

        assertEquals(
                "BANK_TRANSFER",
                booking.getPaymentMethod());

        assertEquals(
                originalPaidAt,
                booking.getPaidAt());

        assertSame(
                paidByStaff,
                booking.getPaidByStaff());

        assertEquals(
                PaymentStatus.PAID,
                response.paymentStatus());

        assertEquals(
                "BANK_TRANSFER",
                response.paymentMethod());

        assertEquals(
                "Test Staff",
                response.paidBy());

        verify(bookingRepo, times(1)).save(same(booking));

        verify(notificationService, times(1))
                .sendBookingCancelledByStaff(same(booking));
    }
}

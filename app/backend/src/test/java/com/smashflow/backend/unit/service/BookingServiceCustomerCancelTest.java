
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
import com.smashflow.backend.modules.booking.recurring.model.RecurringBooking;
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

class BookingServiceCustomerCancelTest {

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
    private User paidByStaff;

    @BeforeEach
    void setUp() {

        customer = new User();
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
        court.setImageUrl("test.jpg");
        court.setDescription("Test court");

        booking = new Booking();
        booking.setId(1L);
        booking.setBookingCode("SF-TEST-001");
        booking.setCustomer(customer);
        booking.setCourt(court);

        // Đảm bảo booking còn cách giờ chơi hơn 1 tiếng
        booking.setBookingDate(LocalDate.now().plusDays(2));
        booking.setStartTime(LocalTime.of(20, 0));
        booking.setEndTime(LocalTime.of(21, 0));

        booking.setCourtPrice(new BigDecimal("120000"));
        booking.setServicePrice(BigDecimal.ZERO);
        booking.setTotalAmount(new BigDecimal("120000"));

        booking.setBookingStatus(BookingStatus.CONFIRMED);
        booking.setPaymentStatus(PaymentStatus.PAID);
        booking.setPaymentMethod("BANK_TRANSFER");

        booking.setPaidAt(LocalDateTime.now().minusMinutes(10));
        booking.setPaidByStaff(paidByStaff);
        booking.setCreatedAt(LocalDateTime.now());
        booking.setExpireAt(LocalDateTime.now().plusMinutes(20));

        when(bookingRepo.findByIdForUpdate(1L))
                .thenReturn(Optional.of(booking));

        when(bookingRepo.findById(1L))
                .thenReturn(Optional.of(booking));

        when(bookingRepo.save(any(Booking.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        when(bookingServiceRepo.findByBooking_IdOrderByIdAsc(1L))
                .thenReturn(List.of());
    }

    // UF09-UTCID01: Khách hủy booking hợp lệ
    @Test
    void cancelBookingByCustomer_success() {

        LocalDateTime originalPaidAt = booking.getPaidAt();
        String originalPaymentMethod = booking.getPaymentMethod();
        User originalPaidByStaff = booking.getPaidByStaff();

        var response = bookingService.cancelBookingByCustomer(
                1L,
                7L,
                "  Đổi kế hoạch  ");

        assertNotNull(response);

        assertEquals(
                BookingStatus.CANCELLED.name(),
                response.getBookingStatus());

        assertEquals(
                BookingStatus.CANCELLED,
                booking.getBookingStatus());

        assertEquals("Đổi kế hoạch", booking.getCancelReason());
        assertEquals("Đổi kế hoạch", response.getCancelReason());

        assertNotNull(booking.getCancelledAt());
        assertNotNull(response.getCancelledAt());

        assertNull(booking.getExpireAt());

        // Giao dịch thanh toán phải được giữ nguyên
        assertEquals(PaymentStatus.PAID, booking.getPaymentStatus());
        assertEquals(originalPaidAt, booking.getPaidAt());
        assertEquals(originalPaymentMethod, booking.getPaymentMethod());
        assertSame(originalPaidByStaff, booking.getPaidByStaff());

        verify(bookingRepo, times(1)).save(same(booking));

        verify(notificationService, times(1))
                .sendBookingCancelledByCustomer(same(booking));
    }

    // UF09-UTCID02: Sai owner
    @Test
    void cancelBookingByCustomer_rejectsWrongOwner() {

        // Scenario 1: Không đúng khách sở hữu
        ResourceNotFoundException wrongOwner = assertThrows(
                ResourceNotFoundException.class,
                () -> bookingService.cancelBookingByCustomer(
                        1L, 404L, "Đổi kế hoạch"));

        assertEquals(
                "Không tìm thấy thông tin booking",
                wrongOwner.getMessage());

        verify(bookingRepo, never()).save(any(Booking.class));
    }

    // UF09-UTCID05: Booking thuộc recurring package (tách từ UTCID02)
    @Test
    void cancelBookingByCustomer_rejectsRecurringBooking() {

        RecurringBooking recurring = new RecurringBooking();
        booking.setRecurringBooking(recurring);

        ResourceNotFoundException packageException = assertThrows(
                ResourceNotFoundException.class,
                () -> bookingService.cancelBookingByCustomer(
                        1L, 7L, "Đổi kế hoạch"));

        assertEquals(
                "Không tìm thấy thông tin booking",
                packageException.getMessage());

        verify(bookingRepo, never()).save(any(Booking.class));

        verify(notificationService, never())
                .sendBookingCancelledByCustomer(any(Booking.class));
    }

    // UF09-UTCID03: Không cho hủy booking đã check-in hoặc kết thúc
    @Test
    void cancelBookingByCustomer_rejectsInvalidStatuses() {

        BookingStatus[] invalidStatuses = {
                BookingStatus.CHECKED_IN,
                BookingStatus.COMPLETED,
                BookingStatus.NO_SHOW,
                BookingStatus.CANCELLED
        };

        for (BookingStatus status : invalidStatuses) {

            booking.setBookingStatus(status);

            IllegalStateException exception = assertThrows(
                    IllegalStateException.class,
                    () -> bookingService.cancelBookingByCustomer(
                            1L, 7L, "Đổi kế hoạch"));

            assertEquals(
                    "Chỉ có thể hủy booking đang chờ xác nhận hoặc đã xác nhận",
                    exception.getMessage());

            assertEquals(status, booking.getBookingStatus());
        }

        verify(bookingRepo, never()).save(any(Booking.class));

        verify(notificationService, never())
                .sendBookingCancelledByCustomer(any(Booking.class));
    }

    // UF09-UTCID04: Hủy khi chỉ còn 40 phút trước giờ chơi
    @Test
    void cancelBookingByCustomer_rejectsWithinOneHour() {

        // Scenario 1: Chỉ còn 40 phút trước giờ chơi
        LocalDateTime nearStart = LocalDateTime.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).plusMinutes(40);

        booking.setBookingDate(nearStart.toLocalDate());
        booking.setStartTime(nearStart.toLocalTime());
        booking.setEndTime(nearStart.toLocalTime().plusHours(1));

        IllegalStateException timeException = assertThrows(
                IllegalStateException.class,
                () -> bookingService.cancelBookingByCustomer(
                        1L, 7L, "Đổi kế hoạch"));

        assertEquals(
                "Chỉ có thể hủy booking trước giờ chơi ít nhất 1 giờ",
                timeException.getMessage());

        verify(bookingRepo, never()).save(any(Booking.class));
    }

    // UF09-UTCID06: Giờ chơi còn xa nhưng reason bị bỏ trống (tách từ UTCID04)
    @Test
    void cancelBookingByCustomer_rejectsBlankReason() {

        LocalDateTime futureStart = LocalDateTime.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(2);

        booking.setBookingDate(futureStart.toLocalDate());
        booking.setStartTime(LocalTime.of(20, 0));
        booking.setEndTime(LocalTime.of(21, 0));

        IllegalArgumentException blankReason = assertThrows(
                IllegalArgumentException.class,
                () -> bookingService.cancelBookingByCustomer(
                        1L, 7L, "   "));

        assertEquals(
                "Vui lòng nhập lý do hủy booking",
                blankReason.getMessage());

        assertEquals(
                BookingStatus.CONFIRMED,
                booking.getBookingStatus());

        verify(bookingRepo, never()).save(any(Booking.class));

        verify(notificationService, never())
                .sendBookingCancelledByCustomer(any(Booking.class));
    }
}

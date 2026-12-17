
package com.smashflow.backend.modules.bookings.single.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.smashflow.backend.common.exception.ResourceNotFoundException;
import com.smashflow.backend.modules.booking.addon.repository.BookingServiceRepository;
import com.smashflow.backend.modules.booking.notification.BookingNotificationService;
import com.smashflow.backend.modules.booking.recurring.repository.RecurringBookingRepository;
import com.smashflow.backend.modules.booking.single.dto.request.CreateBookingRequest;
import com.smashflow.backend.modules.booking.single.exception.BookingConflictException;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;
import com.smashflow.backend.modules.booking.single.repository.BookingRepository;
import com.smashflow.backend.modules.court.model.BusinessHourConfig;
import com.smashflow.backend.modules.court.model.Court;
import com.smashflow.backend.modules.court.model.enums.CourtStatus;
import com.smashflow.backend.modules.court.model.enums.CourtType;
import com.smashflow.backend.modules.court.repository.BusinessHourConfigRepository;
import com.smashflow.backend.modules.court.repository.CourtRepository;
import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.modules.identity.user.model.enums.UserStatus;
import com.smashflow.backend.modules.identity.user.repository.UserRepository;
import com.smashflow.backend.modules.pricing.service.PricingService;
import com.smashflow.backend.modules.booking.single.service.BookingService;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

    private static final Long CUSTOMER_ID = 7L;
    private static final Long COURT_ID = 1L;

    private static final LocalTime START_TIME = LocalTime.of(20, 0);

    private static final LocalTime END_TIME = LocalTime.of(21, 0);

    @Mock
    private UserRepository userRepo;

    @Mock
    private CourtRepository courtRepo;

    @Mock
    private BookingRepository bookingRepo;

    @Mock
    private BusinessHourConfigRepository businessHourConfigRepo;

    @Mock
    private PricingService pricingService;

    @Mock
    private RecurringBookingRepository recurringBookingRepo;

    @Mock
    private BookingServiceRepository bookingServiceRepo;

    @Mock
    private BookingNotificationService notificationService;

    @InjectMocks
    private BookingService bookingService;

    private User customer;
    private Court court;
    private BusinessHourConfig businessConfig;

    private LocalDate futureDate;

    @BeforeEach
    void setUp() {
        futureDate = LocalDate.now(VN_ZONE).plusDays(2);

        customer = new User();
        customer.setId(CUSTOMER_ID);
        customer.setStatus(UserStatus.ACTIVE);

        court = new Court();
        court.setId(COURT_ID);
        court.setName("Court 01");
        court.setCourtType(CourtType.STANDARD_INDOOR);
        court.setStatus(CourtStatus.ACTIVE);

        businessConfig = new BusinessHourConfig();
        businessConfig.setId((short) 1);
        businessConfig.setOpeningTime(LocalTime.of(4, 0));
        businessConfig.setClosingTime(LocalTime.of(23, 0));
        businessConfig.setPeakStartTime(LocalTime.of(17, 0));
        businessConfig.setPeakEndTime(LocalTime.of(20, 0));
    }

    private CreateBookingRequest validRequest() {
        return new CreateBookingRequest(
                COURT_ID,
                futureDate,
                START_TIME,
                END_TIME);
    }

    private void arrangeValidDependencies() {
        when(userRepo.findById(CUSTOMER_ID))
                .thenReturn(Optional.of(customer));

        when(courtRepo.findById(COURT_ID))
                .thenReturn(Optional.of(court));

        when(businessHourConfigRepo.findById((short) 1))
                .thenReturn(Optional.of(businessConfig));
    }

    private void arrangeNoOverlap(
            CreateBookingRequest request,
            boolean hasOverlap) {

        when(bookingRepo.existsOverlap(
                eq(request.courtId()),
                eq(request.bookingDate()),
                eq(request.startTime()),
                eq(request.endTime()),
                anyCollection()))
                .thenReturn(hasOverlap);
    }

    // UTCID01 - Tạo booking hợp lệ
    @Test
    @DisplayName("UTCID01: Tạo booking hợp lệ")
    void createBooking_ValidRequest_ShouldSavePendingBooking() {
        CreateBookingRequest request = validRequest();
        arrangeValidDependencies();
        arrangeNoOverlap(request, false);

        BigDecimal expectedPrice = new BigDecimal("100000");

        when(pricingService.calculateCourtPrice(
                CourtType.STANDARD_INDOOR,
                START_TIME,
                END_TIME))
                .thenReturn(expectedPrice);

        when(bookingRepo.save(any(Booking.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Booking result = bookingService.createBooking(
                request, CUSTOMER_ID);

        assertNotNull(result);

        assertTrue(result.getBookingCode().startsWith("BK"));
        assertEquals(customer, result.getCustomer());
        assertEquals(court, result.getCourt());

        assertEquals(futureDate, result.getBookingDate());
        assertEquals(START_TIME, result.getStartTime());
        assertEquals(END_TIME, result.getEndTime());

        assertEquals(expectedPrice, result.getCourtPrice());
        assertEquals(BigDecimal.ZERO, result.getServicePrice());
        assertEquals(expectedPrice, result.getTotalAmount());

        assertEquals(BookingStatus.PENDING, result.getBookingStatus());
        assertEquals(PaymentStatus.UNPAID, result.getPaymentStatus());

        assertNotNull(result.getCreatedAt());
        assertEquals(
                result.getCreatedAt().plusMinutes(10),
                result.getExpireAt());

        verify(pricingService).calculateCourtPrice(
                CourtType.STANDARD_INDOOR,
                START_TIME,
                END_TIME);

        verify(bookingRepo).save(any(Booking.class));
    }

    // UTCID02 - Không tìm thấy khách hàng
    @Test
    @DisplayName("UTCID02: Không tìm thấy khách hàng")
    void createBooking_CustomerNotFound_ShouldThrowException() {
        CreateBookingRequest request = validRequest();

        when(userRepo.findById(CUSTOMER_ID))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> bookingService.createBooking(request, CUSTOMER_ID));

        assertEquals("Không tìm thấy khách hàng", exception.getMessage());

        verifyNoInteractions(
                courtRepo,
                businessHourConfigRepo,
                bookingRepo,
                pricingService);
    }

    // UTCID03 - Không tìm thấy sân
    @Test
    @DisplayName("UTCID03: Không tìm thấy sân")
    void createBooking_CourtNotFound_ShouldThrowException() {
        CreateBookingRequest request = new CreateBookingRequest(
                404L,
                futureDate,
                START_TIME,
                END_TIME);

        when(userRepo.findById(CUSTOMER_ID))
                .thenReturn(Optional.of(customer));

        when(courtRepo.findById(404L))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> bookingService.createBooking(request, CUSTOMER_ID));

        assertEquals("Không tìm thấy sân", exception.getMessage());

        verifyNoInteractions(
                businessHourConfigRepo,
                bookingRepo,
                pricingService);
    }

    // UTCID04 - Khách hàng bị khóa
    @Test
    @DisplayName("UTCID04: Khách hàng không ở trạng thái ACTIVE")
    void createBooking_LockedCustomer_ShouldThrowException() {
        CreateBookingRequest request = validRequest();

        customer.setStatus(UserStatus.LOCKED);
        arrangeValidDependencies();

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> bookingService.createBooking(request, CUSTOMER_ID));

        assertEquals(
                "Tài khoản hiện không thể đặt sân",
                exception.getMessage());

        verifyNoInteractions(bookingRepo, pricingService);
    }

    // UTCID05 - Khung giờ đã có booking
    @Test
    @DisplayName("UTCID05: Khung giờ đã được đặt")
    void createBooking_OverlappingBooking_ShouldThrowConflict() {
        CreateBookingRequest request = validRequest();

        arrangeValidDependencies();
        arrangeNoOverlap(request, true);

        BookingConflictException exception = assertThrows(
                BookingConflictException.class,
                () -> bookingService.createBooking(request, CUSTOMER_ID));

        assertEquals(
                "Khung giờ này đã được đặt",
                exception.getMessage());

        verifyNoInteractions(pricingService);
        verify(bookingRepo, never()).save(any(Booking.class));
    }

    // UTCID06 - Thời điểm bắt đầu đã qua hoặc đúng hiện tại
    @Test
    @DisplayName("UTCID06: Không cho đặt sân ở thời điểm đã qua hoặc hiện tại")
    void createBooking_StartTimeAtOrBeforeNow_ShouldThrowException() {
        arrangeValidDependencies();

        LocalDateTime boundaryTime = LocalDateTime.now(VN_ZONE)
                .truncatedTo(ChronoUnit.MINUTES);

        CreateBookingRequest request = new CreateBookingRequest(
                COURT_ID,
                boundaryTime.toLocalDate(),
                boundaryTime.toLocalTime(),
                boundaryTime.toLocalTime().plusMinutes(30));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> bookingService.createBooking(request, CUSTOMER_ID));

        assertEquals(
                "Không thể đặt khung giờ đã qua",
                exception.getMessage());

        verifyNoInteractions(bookingRepo, pricingService);
    }

    // UTCID07 - Giờ kết thúc không sau giờ bắt đầu
    @Test
    @DisplayName("UTCID07: Giờ kết thúc phải sau giờ bắt đầu")
    void createBooking_EndTimeNotAfterStart_ShouldThrowException() {
        arrangeValidDependencies();

        CreateBookingRequest request = new CreateBookingRequest(
                COURT_ID,
                futureDate,
                LocalTime.of(20, 0),
                LocalTime.of(20, 0));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> bookingService.createBooking(request, CUSTOMER_ID));

        assertEquals(
                "Giờ kết thúc phải sau giờ bắt đầu",
                exception.getMessage());

        verifyNoInteractions(bookingRepo, pricingService);
    }

    // UTCID08 - Thời gian không theo mốc 30 phút
    @Test
    @DisplayName("UTCID08: Thời gian đặt sân không theo mốc 30 phút")
    void createBooking_InvalidHalfHourSlot_ShouldThrowException() {
        arrangeValidDependencies();

        CreateBookingRequest request = new CreateBookingRequest(
                COURT_ID,
                futureDate,
                LocalTime.of(18, 15),
                LocalTime.of(19, 15));

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> bookingService.createBooking(request, CUSTOMER_ID));

        assertEquals(
                "Giờ đặt sân phải theo mốc 30 phút",
                exception.getMessage());

        verifyNoInteractions(bookingRepo, pricingService);
    }

    // UTCID09 - Ngoài giờ hoạt động hoặc sân bị bảo trì
    @Test
    @DisplayName("UTCID09: Không cho đặt ngoài giờ hoạt động")
    void createBooking_OutsideBusinessHours_ShouldThrowException() {
        arrangeValidDependencies();

        // Trường hợp 1: Đặt ngoài giờ hoạt động
        CreateBookingRequest outsideHoursRequest = new CreateBookingRequest(
                COURT_ID,
                futureDate,
                LocalTime.of(3, 30),
                LocalTime.of(4, 30));

        IllegalArgumentException outsideHoursException = assertThrows(
                IllegalArgumentException.class,
                () -> bookingService.createBooking(
                        outsideHoursRequest, CUSTOMER_ID));

        assertTrue(outsideHoursException.getMessage()
                .contains("Sân chỉ hoạt động từ"));

        verifyNoInteractions(bookingRepo, pricingService);
    }

    // UTCID11 - Sân đang bảo trì trong khung giờ được đặt (tách từ UTCID09)
    @Test
    @DisplayName("UTCID11: Không cho đặt khi sân đang bảo trì")
    void createBooking_BlockedCourt_ShouldThrowException() {
        arrangeValidDependencies();

        court.setStatus(CourtStatus.MAINTENANCE);
        court.setStatusStartAt(
                LocalDateTime.of(futureDate, LocalTime.of(20, 0)));
        court.setStatusEndAt(
                LocalDateTime.of(futureDate, LocalTime.of(21, 0)));

        CreateBookingRequest blockedCourtRequest = validRequest();

        IllegalArgumentException blockedCourtException = assertThrows(
                IllegalArgumentException.class,
                () -> bookingService.createBooking(
                        blockedCourtRequest, CUSTOMER_ID));

        assertTrue(blockedCourtException.getMessage()
                .contains("bảo trì hoặc ngưng hoạt động"));

        verifyNoInteractions(bookingRepo, pricingService);
    }

    // UTCID10 - Không tìm thấy cấu hình giờ hoạt động
    @Test
    @DisplayName("UTCID10: Không tìm thấy cấu hình giờ hoạt động")
    void createBooking_BusinessHourConfigNotFound_ShouldThrowException() {
        CreateBookingRequest request = validRequest();

        when(userRepo.findById(CUSTOMER_ID))
                .thenReturn(Optional.of(customer));

        when(courtRepo.findById(COURT_ID))
                .thenReturn(Optional.of(court));

        when(businessHourConfigRepo.findById((short) 1))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> bookingService.createBooking(request, CUSTOMER_ID));

        assertEquals(
                "Chưa có cấu hình giờ hoạt động",
                exception.getMessage());

        verifyNoInteractions(bookingRepo, pricingService);
    }
}

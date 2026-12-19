package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.smashflow.backend.common.exception.ResourceNotFoundException;
import com.smashflow.backend.modules.booking.addon.repository.BookingServiceRepository;
import com.smashflow.backend.modules.booking.notification.BookingNotificationService;
import com.smashflow.backend.modules.booking.recurring.repository.RecurringBookingRepository;
import com.smashflow.backend.modules.booking.single.dto.request.RescheduleBookingRequest;
import com.smashflow.backend.modules.booking.single.dto.response.BookingDetailResponse;
import com.smashflow.backend.modules.booking.single.exception.BookingConflictException;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;
import com.smashflow.backend.modules.booking.single.repository.BookingRepository;
import com.smashflow.backend.modules.booking.single.service.BookingService;
import com.smashflow.backend.modules.court.model.Court;
import com.smashflow.backend.modules.court.model.enums.CourtStatus;
import com.smashflow.backend.modules.court.repository.BusinessHourConfigRepository;
import com.smashflow.backend.modules.court.repository.CourtRepository;
import com.smashflow.backend.modules.identity.user.repository.UserRepository;
import com.smashflow.backend.modules.pricing.service.PricingService;
import com.smashflow.backend.unit.support.UnitFixtures;

/** UF11 – BookingService.rescheduleBookingByCustomer(Long, Long, RescheduleBookingRequest). */
class BookingServiceCustomerRescheduleTest {

    private final UserRepository userRepo = mock(UserRepository.class);
    private final CourtRepository courtRepo = mock(CourtRepository.class);
    private final BookingRepository bookingRepo = mock(BookingRepository.class);
    private final BusinessHourConfigRepository businessHourConfigRepo = mock(BusinessHourConfigRepository.class);
    private final PricingService pricingService = mock(PricingService.class);
    private final RecurringBookingRepository recurringBookingRepo = mock(RecurringBookingRepository.class);
    private final BookingServiceRepository bookingServiceRepo = mock(BookingServiceRepository.class);
    private final BookingNotificationService notificationService = mock(BookingNotificationService.class);

    private final BookingService bookingService = new BookingService(userRepo, courtRepo, bookingRepo,
            businessHourConfigRepo, pricingService, recurringBookingRepo, bookingServiceRepo, notificationService);

    private Booking booking;
    private Court court;
    private LocalDate bookingDate;

    @BeforeEach
    void setUp() {
        court = UnitFixtures.court();
        bookingDate = UnitFixtures.day(2);
        booking = UnitFixtures.booking(1L, UnitFixtures.customer(), court, bookingDate,
                LocalTime.of(20, 0), LocalTime.of(21, 0), BookingStatus.CONFIRMED, PaymentStatus.PAID);

        when(bookingRepo.findByIdForUpdate(1L)).thenReturn(Optional.of(booking));
        when(bookingRepo.findById(1L)).thenReturn(Optional.of(booking));
        when(businessHourConfigRepo.findById((short) 1)).thenReturn(Optional.of(UnitFixtures.businessHours()));
        when(bookingRepo.existsOverlapExcluding(anyLong(), any(), any(), any(), anyLong(), anyList())).thenReturn(false);
        when(bookingRepo.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
        when(bookingServiceRepo.findByBooking_IdOrderByIdAsc(1L)).thenReturn(List.of());
    }

    private void assertUnchanged() {
        assertEquals(bookingDate, booking.getBookingDate());
        assertEquals(LocalTime.of(20, 0), booking.getStartTime());
        assertEquals(LocalTime.of(21, 0), booking.getEndTime());
        verify(bookingRepo, never()).save(any(Booking.class));
    }

    @Test
    @DisplayName("UF11-UTCID01: Khách dời lịch hợp lệ trong cùng ngày")
    void rescheduleByCustomer_success() {
        BookingDetailResponse res = bookingService.rescheduleBookingByCustomer(1L, 7L,
                new RescheduleBookingRequest(bookingDate, LocalTime.of(20, 30), LocalTime.of(21, 30)));

        assertEquals(LocalTime.of(20, 30), booking.getStartTime());
        assertEquals(LocalTime.of(21, 30), booking.getEndTime());
        assertEquals(bookingDate, booking.getBookingDate());
        assertEquals(1L, booking.getCourt().getId());
        assertEquals(LocalTime.of(20, 30), res.getStartTime());
        verify(bookingRepo, times(1)).save(booking);
        // Luồng khách tự dời lịch hiện không gửi email
        verifyNoInteractions(notificationService);
    }

    @Test
    @DisplayName("UF11-UTCID02: Sai chủ sở hữu booking")
    void rescheduleByCustomer_wrongOwner() {
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> bookingService.rescheduleBookingByCustomer(1L, 404L,
                        new RescheduleBookingRequest(bookingDate, LocalTime.of(20, 30), LocalTime.of(21, 30))));
        assertEquals("Không tìm thấy thông tin booking", ex.getMessage());
        assertUnchanged();
    }

    @Test
    @DisplayName("UF11-UTCID03: Dời sang ngày khác")
    void rescheduleByCustomer_differentDate() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> bookingService.rescheduleBookingByCustomer(1L, 7L,
                        new RescheduleBookingRequest(bookingDate.plusDays(1), LocalTime.of(20, 0), LocalTime.of(21, 0))));
        assertEquals("Khách chỉ có thể dời lịch trong cùng ngày đã đặt", ex.getMessage());
        assertUnchanged();
    }

    @Test
    @DisplayName("UF11-UTCID04: Giờ chơi cũ chỉ còn đúng 1 giờ")
    void rescheduleByCustomer_withinOneHour() {
        LocalDateTime start = UnitFixtures.now().plusHours(1);
        booking.setBookingDate(start.toLocalDate());
        booking.setStartTime(start.toLocalTime());
        booking.setEndTime(start.toLocalTime().plusHours(1));

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> bookingService.rescheduleBookingByCustomer(1L, 7L,
                        new RescheduleBookingRequest(start.toLocalDate(), LocalTime.of(20, 0), LocalTime.of(21, 0))));
        assertEquals("Chỉ có thể dời lịch trước giờ chơi ít nhất 1 giờ", ex.getMessage());
        verify(bookingRepo, never()).save(any(Booking.class));
    }

    @Test
    @DisplayName("UF11-UTCID05: Khung giờ mới bị trùng booking khác")
    void rescheduleByCustomer_conflict() {
        when(bookingRepo.existsOverlapExcluding(anyLong(), any(), any(), any(), anyLong(), anyList())).thenReturn(true);

        BookingConflictException ex = assertThrows(BookingConflictException.class,
                () -> bookingService.rescheduleBookingByCustomer(1L, 7L,
                        new RescheduleBookingRequest(bookingDate, LocalTime.of(20, 30), LocalTime.of(21, 30))));
        assertEquals("Khung giờ mới đã có booking khác", ex.getMessage());
        assertUnchanged();
    }

    @Test
    @DisplayName("UF11-UTCID06: Thời lượng mới khác thời lượng cũ")
    void rescheduleByCustomer_differentDuration() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> bookingService.rescheduleBookingByCustomer(1L, 7L,
                        new RescheduleBookingRequest(bookingDate, LocalTime.of(20, 0), LocalTime.of(22, 0))));
        assertEquals("Dời lịch phải giữ nguyên thời lượng buổi", ex.getMessage());
        assertUnchanged();
    }

    @Test
    @DisplayName("UF11-UTCID07: Sân bảo trì trong khung giờ mới")
    void rescheduleByCustomer_courtBlocked() {
        court.setStatus(CourtStatus.MAINTENANCE);
        court.setStatusStartAt(LocalDateTime.of(bookingDate, LocalTime.of(20, 30)));
        court.setStatusEndAt(LocalDateTime.of(bookingDate, LocalTime.of(22, 0)));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> bookingService.rescheduleBookingByCustomer(1L, 7L,
                        new RescheduleBookingRequest(bookingDate, LocalTime.of(20, 30), LocalTime.of(21, 30))));
        assertEquals("Sân đang bảo trì hoặc ngưng hoạt động trong khung giờ mới", ex.getMessage());
        assertUnchanged();
    }
}

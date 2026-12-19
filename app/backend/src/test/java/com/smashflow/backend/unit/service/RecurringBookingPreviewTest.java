package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.smashflow.backend.common.exception.ResourceNotFoundException;
import com.smashflow.backend.modules.booking.recurring.dto.request.RecurringBookingPreviewRequest;
import com.smashflow.backend.modules.booking.recurring.dto.response.RecurringBookingPreviewResponse;
import com.smashflow.backend.modules.booking.recurring.repository.RecurringBookingRepository;
import com.smashflow.backend.modules.booking.recurring.service.RecurringBookingService;
import com.smashflow.backend.modules.booking.single.repository.BookingRepository;
import com.smashflow.backend.modules.court.model.DayOfWeek;
import com.smashflow.backend.modules.court.repository.BusinessHourConfigRepository;
import com.smashflow.backend.modules.court.repository.CourtRepository;
import com.smashflow.backend.modules.identity.user.repository.UserRepository;
import com.smashflow.backend.modules.pricing.model.DiscountConfig;
import com.smashflow.backend.modules.pricing.model.enums.DiscountStatus;
import com.smashflow.backend.modules.pricing.repository.DiscountConfigRepository;
import com.smashflow.backend.modules.pricing.service.PricingService;
import com.smashflow.backend.unit.support.UnitFixtures;

/** UF13 – RecurringBookingService.previewRecurringBooking(RecurringBookingPreviewRequest). */
class RecurringBookingPreviewTest {

    private final BookingRepository bookingRepo = mock(BookingRepository.class);
    private final CourtRepository courtRepo = mock(CourtRepository.class);
    private final DiscountConfigRepository discountRepo = mock(DiscountConfigRepository.class);
    private final BusinessHourConfigRepository businessHourRepo = mock(BusinessHourConfigRepository.class);
    private final PricingService pricingService = mock(PricingService.class);
    private final UserRepository userRepo = mock(UserRepository.class);
    private final RecurringBookingRepository recurringRepo = mock(RecurringBookingRepository.class);

    private final RecurringBookingService service = new RecurringBookingService(bookingRepo, courtRepo, discountRepo,
            businessHourRepo, pricingService, userRepo, recurringRepo);

    /** D1: thứ Hai trong tương lai. */
    private LocalDate d1;

    @BeforeEach
    void setUp() {
        d1 = UnitFixtures.futureMonday();
        when(courtRepo.findById(1L)).thenReturn(Optional.of(UnitFixtures.court()));
        when(courtRepo.findById(404L)).thenReturn(Optional.empty());
        when(businessHourRepo.findById((short) 1)).thenReturn(Optional.of(UnitFixtures.businessHours()));
        when(pricingService.calculateCourtPrice(any(), any(), any())).thenReturn(new BigDecimal("100000"));
        when(bookingRepo.existsOverlap(anyLong(), any(), any(), any(), any())).thenReturn(false);
        when(discountRepo.findApplicableDiscount(any(), anyInt())).thenReturn(Optional.empty());
    }

    private RecurringBookingPreviewRequest request(Long courtId, LocalTime start, LocalTime end,
            List<DayOfWeek> days, LocalDate from, LocalDate to) {
        return new RecurringBookingPreviewRequest(courtId, start, end, days, from, to);
    }

    private DiscountConfig discount(int minMonths, String percent) {
        DiscountConfig d = new DiscountConfig();
        d.setId(1L);
        d.setMinMonths(minMonths);
        d.setDiscountPercent(new BigDecimal(percent));
        d.setStatus(DiscountStatus.ACTIVE);
        return d;
    }

    @Test
    @DisplayName("UF13-UTCID01: 12 tuần, Thứ 2 + Thứ 4, áp dụng chiết khấu 3 tháng 10%")
    void preview_success_withDiscount() {
        when(discountRepo.findApplicableDiscount(DiscountStatus.ACTIVE, 3)).thenReturn(Optional.of(discount(3, "10")));

        RecurringBookingPreviewResponse res = service.previewRecurringBooking(request(1L, LocalTime.of(20, 0),
                LocalTime.of(21, 0), List.of(DayOfWeek.MON, DayOfWeek.WED), d1, d1.plusDays(83)));

        assertEquals(24, res.totalSessions());
        assertEquals(0, new BigDecimal("10").compareTo(res.discountPercent()));
        assertEquals(0, new BigDecimal("2160000").compareTo(res.totalPrice()));
        assertTrue(res.conflictingSlotList().isEmpty());
    }

    @Test
    @DisplayName("UF13-UTCID02: Có buổi bị trùng thì trả về danh sách conflict")
    void preview_reportsConflicts() {
        LocalDate firstWednesday = d1.plusDays(2);
        when(bookingRepo.existsOverlap(anyLong(), eq(firstWednesday), any(), any(), any())).thenReturn(true);

        RecurringBookingPreviewResponse res = service.previewRecurringBooking(request(1L, LocalTime.of(20, 0),
                LocalTime.of(21, 0), List.of(DayOfWeek.MON, DayOfWeek.WED), d1, d1.plusDays(83)));

        assertEquals(1, res.conflictingSlotList().size());
        assertEquals(firstWednesday, res.conflictingSlotList().get(0).date());
        assertEquals("WEDNESDAY", res.conflictingSlotList().get(0).dayOfWeek());
        assertEquals(24, res.totalSessions());
    }

    @Test
    @DisplayName("UF13-UTCID03: Khoảng ngày không có thứ nào được chọn")
    void preview_noMatchingDay() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.previewRecurringBooking(request(1L, LocalTime.of(20, 0), LocalTime.of(21, 0),
                        List.of(DayOfWeek.MON), d1.plusDays(1), d1.plusDays(5))));
        assertEquals("Không có buổi chơi nào phù hợp với các thứ trong tuần trong khoảng thời gian đã chọn!",
                ex.getMessage());
    }

    @Test
    @DisplayName("UF13-UTCID04: Hai đầu mút đều là Thứ 2 thì được tính cả hai")
    void preview_inclusiveBoundaries() {
        RecurringBookingPreviewResponse res = service.previewRecurringBooking(request(1L, LocalTime.of(20, 0),
                LocalTime.of(21, 0), List.of(DayOfWeek.MON), d1, d1.plusDays(7)));

        assertEquals(2, res.totalSessions());
        assertEquals(0, new BigDecimal("200000").compareTo(res.totalPrice()));
    }

    @Test
    @DisplayName("UF13-UTCID05: Không có chiết khấu ACTIVE phù hợp thì giảm 0%")
    void preview_noActiveDiscount() {
        RecurringBookingPreviewResponse res = service.previewRecurringBooking(request(1L, LocalTime.of(20, 0),
                LocalTime.of(21, 0), List.of(DayOfWeek.MON), d1, d1.plusDays(83)));

        assertEquals(12, res.totalSessions());
        assertEquals(0, BigDecimal.ZERO.compareTo(res.discountPercent()));
        assertEquals(0, new BigDecimal("1200000").compareTo(res.totalPrice()));
        verify(discountRepo).findApplicableDiscount(DiscountStatus.ACTIVE, 3);
    }

    @Test
    @DisplayName("UF13-UTCID06: Sân không tồn tại")
    void preview_courtNotFound() {
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> service.previewRecurringBooking(request(404L, LocalTime.of(20, 0), LocalTime.of(21, 0),
                        List.of(DayOfWeek.MON), d1, d1.plusDays(27))));
        assertEquals("Không tìm thấy sân với ID: 404", ex.getMessage());
    }

    @Test
    @DisplayName("UF13-UTCID07: Ngày kết thúc trước ngày bắt đầu")
    void preview_endDateBeforeStartDate() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.previewRecurringBooking(request(1L, LocalTime.of(20, 0), LocalTime.of(21, 0),
                        List.of(DayOfWeek.MON), d1, d1.minusDays(1))));
        assertEquals("Ngày kết thúc phải sau ngày bắt đầu", ex.getMessage());
    }

    @Test
    @DisplayName("UF13-UTCID08: Khung giờ ngoài giờ hoạt động")
    void preview_outsideBusinessHours() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.previewRecurringBooking(request(1L, LocalTime.of(22, 0), LocalTime.of(23, 0),
                        List.of(DayOfWeek.MON), d1, d1.plusDays(27))));
        assertEquals("Sân chỉ hoạt động từ 06:00 đến 22:00", ex.getMessage());
    }
}

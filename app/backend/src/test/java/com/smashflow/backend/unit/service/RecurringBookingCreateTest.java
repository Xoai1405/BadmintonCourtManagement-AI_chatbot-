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
import org.mockito.ArgumentCaptor;

import com.smashflow.backend.common.exception.ResourceNotFoundException;
import com.smashflow.backend.modules.booking.recurring.dto.request.RecurringBookingPreviewRequest;
import com.smashflow.backend.modules.booking.recurring.dto.response.RecurringBookingResponse;
import com.smashflow.backend.modules.booking.recurring.model.RecurringBooking;
import com.smashflow.backend.modules.booking.recurring.repository.RecurringBookingRepository;
import com.smashflow.backend.modules.booking.recurring.service.RecurringBookingService;
import com.smashflow.backend.modules.booking.single.exception.BookingConflictException;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;
import com.smashflow.backend.modules.booking.single.repository.BookingRepository;
import com.smashflow.backend.modules.booking.staff.dto.request.StaffCreateRecurringBookingRequest;
import com.smashflow.backend.modules.court.model.DayOfWeek;
import com.smashflow.backend.modules.court.repository.BusinessHourConfigRepository;
import com.smashflow.backend.modules.court.repository.CourtRepository;
import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.modules.identity.user.model.enums.Role;
import com.smashflow.backend.modules.identity.user.model.enums.UserStatus;
import com.smashflow.backend.modules.identity.user.repository.UserRepository;
import com.smashflow.backend.modules.pricing.repository.DiscountConfigRepository;
import com.smashflow.backend.modules.pricing.service.PricingService;
import com.smashflow.backend.unit.support.UnitFixtures;

/**
 * UF14.1 – RecurringBookingService.createRecurringBooking(RecurringBookingPreviewRequest, Long).
 * UF14.2 – RecurringBookingService.createRecurringBookingByStaff(StaffCreateRecurringBookingRequest, Long).
 */
class RecurringBookingCreateTest {

    private final BookingRepository bookingRepo = mock(BookingRepository.class);
    private final CourtRepository courtRepo = mock(CourtRepository.class);
    private final DiscountConfigRepository discountRepo = mock(DiscountConfigRepository.class);
    private final BusinessHourConfigRepository businessHourRepo = mock(BusinessHourConfigRepository.class);
    private final PricingService pricingService = mock(PricingService.class);
    private final UserRepository userRepo = mock(UserRepository.class);
    private final RecurringBookingRepository recurringRepo = mock(RecurringBookingRepository.class);

    private final RecurringBookingService service = new RecurringBookingService(bookingRepo, courtRepo, discountRepo,
            businessHourRepo, pricingService, userRepo, recurringRepo);

    private User customer;
    private User staff;
    private LocalDate d1;

    @BeforeEach
    void setUp() {
        customer = UnitFixtures.customer();
        staff = UnitFixtures.staff();
        d1 = UnitFixtures.futureMonday();
        when(userRepo.findById(7L)).thenReturn(Optional.of(customer));
        when(userRepo.findById(2L)).thenReturn(Optional.of(staff));
        when(userRepo.findById(404L)).thenReturn(Optional.empty());
        when(courtRepo.findById(1L)).thenReturn(Optional.of(UnitFixtures.court()));
        when(businessHourRepo.findById((short) 1)).thenReturn(Optional.of(UnitFixtures.businessHours()));
        when(pricingService.calculateCourtPrice(any(), any(), any())).thenReturn(new BigDecimal("100000"));
        when(bookingRepo.existsOverlap(anyLong(), any(), any(), any(), any())).thenReturn(false);
        when(discountRepo.findApplicableDiscount(any(), anyInt())).thenReturn(Optional.empty());
        when(recurringRepo.save(any(RecurringBooking.class))).thenAnswer(inv -> {
            RecurringBooking r = inv.getArgument(0);
            r.setId(1L);
            return r;
        });
    }

    /** 4 thứ Hai liên tiếp: D1, D1+7, D1+14, D1+21. */
    private RecurringBookingPreviewRequest customerRequest() {
        return new RecurringBookingPreviewRequest(1L, LocalTime.of(20, 0), LocalTime.of(21, 0),
                List.of(DayOfWeek.MON), d1, d1.plusDays(27));
    }

    private StaffCreateRecurringBookingRequest staffRequest(Long customerId) {
        return new StaffCreateRecurringBookingRequest(customerId, 1L, LocalTime.of(20, 0), LocalTime.of(21, 0),
                List.of(DayOfWeek.MON), d1, d1.plusDays(27), "CASH");
    }

    @SuppressWarnings("unchecked")
    private List<Booking> savedSessions() {
        ArgumentCaptor<List<Booking>> captor = ArgumentCaptor.forClass(List.class);
        verify(bookingRepo).saveAll(captor.capture());
        return captor.getValue();
    }

    // ===================== UF14.1 createRecurringBooking =====================

    @Test
    @DisplayName("UF14.1-UTCID01: Khách tạo gói 4 buổi, các buổi PENDING/UNPAID giữ chỗ 10 phút")
    void createByCustomer_success() {
        RecurringBookingResponse res = service.createRecurringBooking(customerRequest(), 7L);

        assertEquals(1L, res.recurringBookingId());
        assertEquals(4, res.totalSessions());
        assertEquals(0, new BigDecimal("400000").compareTo(res.totalPrice()));
        assertEquals("ACTIVE", res.status());

        List<Booking> sessions = savedSessions();
        assertEquals(4, sessions.size());
        for (Booking s : sessions) {
            assertEquals(BookingStatus.PENDING, s.getBookingStatus());
            assertEquals(PaymentStatus.UNPAID, s.getPaymentStatus());
            assertEquals(0, new BigDecimal("100000").compareTo(s.getCourtPrice()));
            assertNotNull(s.getExpireAt());
            assertEquals(customer, s.getCustomer());
        }
        assertEquals(d1, sessions.get(0).getBookingDate());
        assertEquals(d1.plusDays(21), sessions.get(3).getBookingDate());
    }

    @Test
    @DisplayName("UF14.1-UTCID02: Có buổi trùng lịch thì không lưu gì")
    void createByCustomer_conflict() {
        when(bookingRepo.existsOverlap(anyLong(), eq(d1.plusDays(7)), any(), any(), any())).thenReturn(true);

        BookingConflictException ex = assertThrows(BookingConflictException.class,
                () -> service.createRecurringBooking(customerRequest(), 7L));
        assertEquals("Khung giờ này đã bị trùng lịch. Không thể hoàn tất đặt lịch!", ex.getMessage());
        verify(recurringRepo, never()).save(any());
        verify(bookingRepo, never()).saveAll(any());
    }

    @Test
    @DisplayName("UF14.1-UTCID03: Không tìm thấy khách hàng")
    void createByCustomer_customerNotFound() {
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> service.createRecurringBooking(customerRequest(), 404L));
        assertEquals("Không tìm thấy thông tin khách hàng!", ex.getMessage());
        verify(recurringRepo, never()).save(any());
    }

    @Test
    @DisplayName("UF14.1-UTCID04: Tài khoản khách đang bị khóa")
    void createByCustomer_customerLocked() {
        customer.setStatus(UserStatus.LOCKED);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.createRecurringBooking(customerRequest(), 7L));
        assertEquals("Tài khoản của bạn hiện đang bị khóa hoặc không thể đặt sân!", ex.getMessage());
        verify(recurringRepo, never()).save(any());
    }

    // ===================== UF14.2 createRecurringBookingByStaff =====================

    @Test
    @DisplayName("UF14.2-UTCID01: Nhân viên tạo gói tại quầy, các buổi CONFIRMED/PAID")
    void createByStaff_success() {
        RecurringBookingResponse res = service.createRecurringBookingByStaff(staffRequest(7L), 2L);

        assertEquals(4, res.totalSessions());
        assertEquals("ACTIVE", res.status());
        List<Booking> sessions = savedSessions();
        assertEquals(4, sessions.size());
        for (Booking s : sessions) {
            assertEquals(BookingStatus.CONFIRMED, s.getBookingStatus());
            assertEquals(PaymentStatus.PAID, s.getPaymentStatus());
            assertEquals("CASH", s.getPaymentMethod());
            assertEquals(staff, s.getPaidByStaff());
            assertEquals(staff, s.getCreatedByStaff());
            assertNull(s.getExpireAt());
        }
    }

    @Test
    @DisplayName("UF14.2-UTCID02: customerId trỏ tới tài khoản không phải khách hàng")
    void createByStaff_notCustomerRole() {
        User other = UnitFixtures.staff();
        other.setId(8L);
        other.setRole(Role.MANAGER);
        when(userRepo.findById(8L)).thenReturn(Optional.of(other));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.createRecurringBookingByStaff(staffRequest(8L), 2L));
        assertEquals("Tài khoản được chọn không phải khách hàng", ex.getMessage());
        verify(recurringRepo, never()).save(any());
    }
}

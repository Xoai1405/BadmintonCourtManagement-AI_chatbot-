package com.smashflow.backend.unit.support;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;

import com.smashflow.backend.modules.booking.addon.repository.BookingServiceRepository;
import com.smashflow.backend.modules.booking.notification.BookingNotificationService;
import com.smashflow.backend.modules.booking.recurring.repository.RecurringBookingRepository;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;
import com.smashflow.backend.modules.booking.single.repository.BookingRepository;
import com.smashflow.backend.modules.booking.single.service.BookingService;
import com.smashflow.backend.modules.court.model.Court;
import com.smashflow.backend.modules.court.repository.BusinessHourConfigRepository;
import com.smashflow.backend.modules.court.repository.CourtRepository;
import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.modules.identity.user.repository.UserRepository;
import com.smashflow.backend.modules.pricing.service.PricingService;

/** Khung dùng chung cho test BookingService (UF21, UF22, UF23). */
public abstract class BookingServiceTestBase {

    protected final UserRepository userRepo = mock(UserRepository.class);
    protected final CourtRepository courtRepo = mock(CourtRepository.class);
    protected final BookingRepository bookingRepo = mock(BookingRepository.class);
    protected final BusinessHourConfigRepository businessHourConfigRepo = mock(BusinessHourConfigRepository.class);
    protected final PricingService pricingService = mock(PricingService.class);
    protected final RecurringBookingRepository recurringBookingRepo = mock(RecurringBookingRepository.class);
    protected final BookingServiceRepository bookingServiceRepo = mock(BookingServiceRepository.class);
    protected final BookingNotificationService notificationService = mock(BookingNotificationService.class);

    protected final BookingService bookingService = new BookingService(userRepo, courtRepo, bookingRepo,
            businessHourConfigRepo, pricingService, recurringBookingRepo, bookingServiceRepo, notificationService);

    protected User customer;
    protected User staff;
    protected Court court;

    @BeforeEach
    protected void baseSetUp() {
        customer = UnitFixtures.customer();
        staff = UnitFixtures.staff();
        court = UnitFixtures.court();
        when(userRepo.findById(7L)).thenReturn(Optional.of(customer));
        when(userRepo.findById(2L)).thenReturn(Optional.of(staff));
        when(userRepo.findById(404L)).thenReturn(Optional.empty());
        when(courtRepo.findById(1L)).thenReturn(Optional.of(court));
        when(courtRepo.findById(404L)).thenReturn(Optional.empty());
        when(businessHourConfigRepo.findById((short) 1)).thenReturn(Optional.of(UnitFixtures.businessHours()));
        when(bookingRepo.existsOverlap(anyLong(), any(), any(), any(), any())).thenReturn(false);
        when(bookingRepo.existsOverlapExcluding(anyLong(), any(), any(), any(), anyLong(), anyList())).thenReturn(false);
        when(bookingRepo.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));
        when(bookingServiceRepo.findByBooking_IdOrderByIdAsc(anyLong())).thenReturn(List.of());
    }

    /** Booking id = 1 (20:00–21:00, cách hôm nay plusDays ngày), được trả về khi khóa theo id 1. */
    protected Booking lockedBooking(int plusDays, BookingStatus status, PaymentStatus payment) {
        Booking b = UnitFixtures.booking(1L, customer, court, UnitFixtures.day(plusDays),
                LocalTime.of(20, 0), LocalTime.of(21, 0), status, payment);
        when(bookingRepo.findByIdForUpdate(1L)).thenReturn(Optional.of(b));
        return b;
    }
}

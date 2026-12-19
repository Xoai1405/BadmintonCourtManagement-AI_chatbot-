package com.smashflow.backend.unit.support;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;

import com.smashflow.backend.modules.booking.notification.BookingNotificationService;
import com.smashflow.backend.modules.booking.recurring.model.RecurringBooking;
import com.smashflow.backend.modules.booking.recurring.model.enums.RecurBookingStatus;
import com.smashflow.backend.modules.booking.recurring.repository.RecurringBookingRepository;
import com.smashflow.backend.modules.booking.recurring.service.RecurringBookingManagementService;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;
import com.smashflow.backend.modules.booking.single.repository.BookingRepository;
import com.smashflow.backend.modules.court.model.Court;
import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.modules.identity.user.repository.UserRepository;

/** Khung dùng chung cho test RecurringBookingManagementService (UF15, UF18, UF19, UF20). */
public abstract class RecurringManagementTestBase {

    protected final RecurringBookingRepository recurringRepo = mock(RecurringBookingRepository.class);
    protected final BookingRepository bookingRepo = mock(BookingRepository.class);
    protected final UserRepository userRepo = mock(UserRepository.class);
    protected final BookingNotificationService notificationService = mock(BookingNotificationService.class);

    protected final RecurringBookingManagementService service = new RecurringBookingManagementService(
            recurringRepo, bookingRepo, userRepo, notificationService);

    protected User customer;
    protected User staff;
    protected Court court;

    @BeforeEach
    protected void baseSetUp() {
        customer = UnitFixtures.customer();
        staff = UnitFixtures.staff();
        court = UnitFixtures.court();
        when(userRepo.findById(2L)).thenReturn(Optional.of(staff));
        when(recurringRepo.findByIdForUpdate(404L)).thenReturn(Optional.empty());
        when(bookingRepo.existsOverlapExcluding(anyLong(), any(), any(), any(), anyLong(), anyList())).thenReturn(false);
    }

    /** Buổi con 20:00–21:00, cách hôm nay plusDays ngày. */
    protected Booking session(Long id, int plusDays, BookingStatus status, PaymentStatus payment) {
        return UnitFixtures.booking(id, customer, court, UnitFixtures.day(plusDays),
                LocalTime.of(20, 0), LocalTime.of(21, 0), status, payment);
    }

    /** Gói id = 1 chứa các buổi được truyền vào; được trả về khi khóa theo id 1. */
    protected RecurringBooking pkg(RecurBookingStatus status, Booking... sessions) {
        LocalDate from = sessions.length == 0 ? UnitFixtures.day(2) : sessions[0].getBookingDate();
        LocalDate to = sessions.length == 0 ? UnitFixtures.day(30) : sessions[sessions.length - 1].getBookingDate();
        RecurringBooking r = UnitFixtures.recurring(customer, court, status, from, to, sessions);
        when(recurringRepo.findByIdForUpdate(1L)).thenReturn(Optional.of(r));
        return r;
    }
}

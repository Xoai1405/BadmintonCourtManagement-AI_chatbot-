package com.smashflow.backend.unit.support;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;

import com.smashflow.backend.modules.booking.recurring.model.RecurringBooking;
import com.smashflow.backend.modules.booking.recurring.model.enums.RecurBookingStatus;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;
import com.smashflow.backend.modules.court.model.BusinessHourConfig;
import com.smashflow.backend.modules.court.model.Court;
import com.smashflow.backend.modules.court.model.DayOfWeek;
import com.smashflow.backend.modules.court.model.enums.CourtStatus;
import com.smashflow.backend.modules.court.model.enums.CourtType;
import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.modules.identity.user.model.enums.Role;
import com.smashflow.backend.modules.identity.user.model.enums.UserStatus;

/**
 * Dữ liệu mẫu dùng chung cho Unit Test (UF11 trở đi).
 * Các mốc thời gian đều tính tương đối theo giờ Việt Nam để test không bị hết hạn theo lịch.
 */
public final class UnitFixtures {

    public static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

    private UnitFixtures() {
    }

    public static LocalDateTime now() {
        return LocalDateTime.now(VN);
    }

    /** Ngày hiện tại + n ngày (giờ Việt Nam). */
    public static LocalDate day(int plusDays) {
        return LocalDate.now(VN).plusDays(plusDays);
    }

    /** Thứ Hai đầu tiên cách hôm nay ít nhất 30 ngày (D1 trong tài liệu). */
    public static LocalDate futureMonday() {
        return LocalDate.now(VN).plusDays(30)
                .with(TemporalAdjusters.nextOrSame(java.time.DayOfWeek.MONDAY));
    }

    public static User customer() {
        User u = new User();
        u.setId(7L);
        u.setFullName("Test Customer");
        u.setEmail("customer@test.com");
        u.setPhoneNumber("0900000001");
        u.setRole(Role.CUSTOMER);
        u.setStatus(UserStatus.ACTIVE);
        u.setEmailVerified(true);
        return u;
    }

    public static User staff() {
        User u = new User();
        u.setId(2L);
        u.setFullName("Test Staff");
        u.setEmail("staff@test.com");
        u.setPhoneNumber("0900000002");
        u.setRole(Role.STAFF);
        u.setStatus(UserStatus.ACTIVE);
        u.setEmailVerified(true);
        return u;
    }

    public static Court court() {
        Court c = new Court();
        c.setId(1L);
        c.setName("Court 1");
        c.setCourtType(CourtType.STANDARD_INDOOR);
        c.setStatus(CourtStatus.ACTIVE);
        return c;
    }

    /** Giờ hoạt động 06:00–22:00, cao điểm 17:00–20:00. */
    public static BusinessHourConfig businessHours() {
        BusinessHourConfig b = new BusinessHourConfig();
        b.setId((short) 1);
        b.setOpeningTime(LocalTime.of(6, 0));
        b.setClosingTime(LocalTime.of(22, 0));
        b.setPeakStartTime(LocalTime.of(17, 0));
        b.setPeakEndTime(LocalTime.of(20, 0));
        return b;
    }

    public static Booking booking(Long id, User customer, Court court, LocalDate date,
            LocalTime start, LocalTime end, BookingStatus status, PaymentStatus payment) {
        Booking b = new Booking();
        b.setId(id);
        b.setBookingCode("BK-TEST-" + id);
        b.setCustomer(customer);
        b.setCourt(court);
        b.setBookingDate(date);
        b.setStartTime(start);
        b.setEndTime(end);
        b.setCourtPrice(new BigDecimal("100000"));
        b.setServicePrice(BigDecimal.ZERO);
        b.setTotalAmount(new BigDecimal("100000"));
        b.setBookingStatus(status);
        b.setPaymentStatus(payment);
        b.setCreatedAt(now());
        return b;
    }

    /** Gói lịch cố định (id = 1) gắn sẵn các buổi con được truyền vào. */
    public static RecurringBooking recurring(User customer, Court court, RecurBookingStatus status,
            LocalDate startDate, LocalDate endDate, Booking... sessions) {
        RecurringBooking r = new RecurringBooking();
        r.setId(1L);
        r.setCustomer(customer);
        r.setCourt(court);
        r.setStartDate(startDate);
        r.setEndDate(endDate);
        r.setDaysOfWeek(new ArrayList<>(List.of(DayOfWeek.MON)));
        r.setStartTime(LocalTime.of(20, 0));
        r.setEndTime(LocalTime.of(21, 0));
        r.setDiscountRate(BigDecimal.ZERO);
        r.setTotalAmount(new BigDecimal("100000").multiply(BigDecimal.valueOf(sessions.length)));
        r.setStatus(status);
        r.setCreatedAt(now());
        List<Booking> list = new ArrayList<>();
        for (Booking s : sessions) {
            s.setRecurringBooking(r);
            list.add(s);
        }
        r.setBookings(list);
        return r;
    }
}

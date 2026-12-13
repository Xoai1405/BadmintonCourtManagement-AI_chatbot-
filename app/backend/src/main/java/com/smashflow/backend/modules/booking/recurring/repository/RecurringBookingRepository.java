package com.smashflow.backend.modules.booking.recurring.repository;

import com.smashflow.backend.modules.booking.recurring.model.RecurringBooking;
import com.smashflow.backend.modules.booking.recurring.model.enums.RecurBookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface RecurringBookingRepository extends JpaRepository<RecurringBooking, Long> {
    List<RecurringBooking> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

    @EntityGraph(attributePaths = { "bookings" })
    Optional<RecurringBooking> findWithBookingsById(Long id);

    // Nạp trước các buổi để tránh truy vấn riêng cho từng gói trong màn tra cứu.
    @EntityGraph(attributePaths = { "bookings", "customer", "court", "bookings.paidByStaff" })
    @Query("select distinct r from RecurringBooking r order by r.createdAt desc")
    List<RecurringBooking> findAllForStaffLookup();

    // Chỉ tải các gói có buổi đang chờ xử lý; bỏ qua bộ lọc ngày ở màn tra cứu.
    @EntityGraph(attributePaths = { "bookings", "customer", "court", "bookings.paidByStaff" })
    @Query("""
            select distinct r from RecurringBooking r
            where r.status = :activeStatus
              and exists (select b.id from Booking b
                          where b.recurringBooking = r and b.bookingStatus = :pendingSessionStatus)
            order by r.createdAt desc
            """)
    List<RecurringBooking> findPendingForStaffLookup(
            @Param("activeStatus") RecurBookingStatus activeStatus,
            @Param("pendingSessionStatus") BookingStatus pendingSessionStatus);

    // Tìm gói theo ngày chơi thực tế (ngày của booking con), không theo ngày
    // bắt đầu/kết thúc của gói hay thứ lặp được khai báo.
    @EntityGraph(attributePaths = { "bookings", "customer", "court", "bookings.paidByStaff" })
    @Query("""
            select distinct r from RecurringBooking r
            where r.status in :visibleStatuses
              and exists (select b.id from Booking b
                          where b.recurringBooking = r
                            and b.bookingDate >= coalesce(:fromDate, b.bookingDate)
                            and b.bookingDate <= coalesce(:toDate, b.bookingDate))
            order by r.startDate asc, r.startTime asc
            """)
    List<RecurringBooking> findForStaffLookup(
            @Param("visibleStatuses") List<RecurBookingStatus> visibleStatuses,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);

    // Khóa dòng gói khi nhân viên xác nhận / hủy để tránh thao tác đồng thời
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from RecurringBooking r where r.id = :id")
    Optional<RecurringBooking> findByIdForUpdate(@Param("id") Long id);

    // Kiểm tra có đơn nào đang dùng mốc chiết khấu này không
    boolean existsByDiscountConfigId(Long discountConfigId);

    boolean existsByCreatedByStaff_Id(Long createdByStaffId);

    long countByCustomer_IdAndStatusNot(Long customerId, RecurBookingStatus status);
}

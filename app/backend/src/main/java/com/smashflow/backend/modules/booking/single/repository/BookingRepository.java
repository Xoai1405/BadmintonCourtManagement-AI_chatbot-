package com.smashflow.backend.modules.booking.single.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    @Query("""
            select case when count(b) > 0 then true else false end
            from Booking b
            where b.court.id = :courtId
              and b.bookingDate = :bookingDate
              and b.bookingStatus in :blockingStatuses
              and b.startTime < :endTime
              and b.endTime > :startTime
            """)
    boolean existsOverlap(
            @Param("courtId") Long courtId,
            @Param("bookingDate") LocalDate bookingDate,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime,
            @Param("blockingStatuses") Collection<BookingStatus> blockingStatuses);

    List<Booking> findByCourt_IdAndBookingDateAndBookingStatusIn(
            Long courtId,
            LocalDate bookingDate,
            Collection<BookingStatus> bookingStatuses);

    List<Booking> findByCourt_IdAndBookingDateGreaterThanEqualAndBookingStatusIn(
            Long courtId,
            LocalDate startDate,
            Collection<BookingStatus> bookingStatuses);

    List<Booking> findAllBookingsByCustomerId(Long customerId);

    // Booking lẻ của khách (không gồm các buổi thuộc gói lịch cố định)
    List<Booking> findByCustomer_IdAndRecurringBookingIsNull(Long customerId);

    // Kiểm tra trùng lịch khi xác nhận: bỏ qua chính booking đang xác nhận
    @Query("""
            select case when count(b) > 0 then true else false end
            from Booking b
            where b.court.id = :courtId
              and b.bookingDate = :bookingDate
              and b.id <> :excludeId
              and b.bookingStatus in :blockingStatuses
              and b.startTime < :endTime
              and b.endTime > :startTime
            """)
    boolean existsOverlapExcluding(
            @Param("courtId") Long courtId,
            @Param("bookingDate") LocalDate bookingDate,
            @Param("startTime") LocalTime startTime,
            @Param("endTime") LocalTime endTime,
            @Param("excludeId") Long excludeId,
            @Param("blockingStatuses") Collection<BookingStatus> blockingStatuses);

    // Danh sách booking lẻ cho nhân viên (không thuộc gói lịch cố định)
    @EntityGraph(attributePaths = { "customer", "court", "createdByStaff", "paidByStaff" })
    @Query("""
            select b from Booking b
            where b.recurringBooking is null
            order by b.bookingDate desc, b.startTime desc
            """)
    List<Booking> findAllSingleBookings();

    // Danh sách tra cứu của nhân viên: booking PENDING luôn được ghim đầu;
    // các trạng thái khác chỉ lấy trong khoảng ngày đã chọn.
    @EntityGraph(attributePaths = { "customer", "court", "createdByStaff", "paidByStaff" })
    @Query("""
            select b from Booking b
            where b.recurringBooking is null
              and (b.bookingStatus = :pendingStatus
              or (b.bookingDate >= coalesce(:fromDate, b.bookingDate)
                       and b.bookingDate <= coalesce(:toDate, b.bookingDate)
                       and b.bookingStatus in :visibleStatuses))
            order by b.bookingDate asc, b.startTime asc
            """)
    List<Booking> findForStaffLookup(
            @Param("pendingStatus") BookingStatus pendingStatus,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            @Param("visibleStatuses") Collection<BookingStatus> visibleStatuses);

    // Khóa dòng booking khi nhân viên thao tác để tránh 2 người xác nhận cùng lúc
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id")
    Optional<Booking> findByIdForUpdate(@Param("id") Long id);

    @Query("select b from Booking b left join fetch b.recurringBooking where b.bookingStatus = :status and b.expireAt is not null and b.expireAt <= :now")
    List<Booking> findExpiredBookings(@Param("status") BookingStatus status, @Param("now") LocalDateTime now);

    /** Booking đã xác nhận nhưng chưa check-in, quá giờ kết thúc theo mốc job truyền vào. */
    @Query("""
            select b.id from Booking b
            where b.bookingStatus = :status
              and (b.bookingDate < :cutoffDate
                   or (b.bookingDate = :cutoffDate and b.endTime <= :cutoffTime))
            """)
    List<Long> findConfirmedBookingIdsEndingAtOrBefore(
            @Param("status") BookingStatus status,
            @Param("cutoffDate") LocalDate cutoffDate,
            @Param("cutoffTime") LocalTime cutoffTime);

    // Đếm lượt đặt theo khách, tách riêng (không tính booking có trạng thái excludedStatus):
    // [customerId, số booking lẻ, số gói lịch cố định, số buổi thuộc gói].
    // Khách chưa có booking sẽ không có dòng.
    @Query("""
            select b.customer.id,
                   count(distinct case when r.id is null then b.id end),
                   count(distinct r.id),
                   count(distinct case when r.id is not null then b.id end)
            from Booking b
            left join b.recurringBooking r
            where b.customer.id in :customerIds
              and b.bookingStatus <> :excludedStatus
            group by b.customer.id
            """)
    List<Object[]> countBookingBreakdownByCustomerIds(
            @Param("customerIds") Collection<Long> customerIds,
            @Param("excludedStatus") BookingStatus excludedStatus);

    boolean existsByCreatedByStaff_IdOrPaidByStaff_Id(Long createdByStaffId, Long paidByStaffId);

    @Query("""
            select coalesce(sum(b.totalAmount), 0)
            from Booking b
            where b.customer.id = :customerId
              and b.paymentStatus in :paidStatuses
              and b.bookingStatus <> :cancelledStatus
            """)
    BigDecimal calculateTotalSpendingByCustomerId(
            @Param("customerId") Long customerId,
            @Param("paidStatuses") Collection<PaymentStatus> paidStatuses,
            @Param("cancelledStatus") BookingStatus cancelledStatus);
}

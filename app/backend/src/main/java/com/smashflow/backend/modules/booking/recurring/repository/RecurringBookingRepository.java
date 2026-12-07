package com.smashflow.backend.modules.booking.recurring.repository;

import com.smashflow.backend.modules.booking.recurring.model.RecurringBooking;
import com.smashflow.backend.modules.booking.recurring.model.enums.RecurBookingStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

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

    // Khóa dòng gói khi nhân viên xác nhận / hủy để tránh thao tác đồng thời
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from RecurringBooking r where r.id = :id")
    Optional<RecurringBooking> findByIdForUpdate(@Param("id") Long id);

    // Kiểm tra có đơn nào đang dùng mốc chiết khấu này không
    boolean existsByDiscountConfigId(Long discountConfigId);

    boolean existsByCreatedByStaff_Id(Long createdByStaffId);

    long countByCustomer_IdAndStatusNot(Long customerId, RecurBookingStatus status);
}

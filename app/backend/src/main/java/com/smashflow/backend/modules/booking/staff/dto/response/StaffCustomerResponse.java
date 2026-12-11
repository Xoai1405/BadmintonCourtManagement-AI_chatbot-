package com.smashflow.backend.modules.booking.staff.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Thông tin khách hàng hiển thị ở màn hình tạo booking tại quầy.
 * Không tính booking đã hủy:
 * - singleBookings: số booking lẻ
 * - recurringPackages: số gói lịch cố định (mỗi gói = 1)
 * - recurringSessions: tổng số buổi thuộc các gói đó
 * - totalBookings = singleBookings + recurringPackages (giữ lại cho tương thích)
 */
public record StaffCustomerResponse(
                Long userId,
                String fullName,
                String phoneNumber,
                String email,
                String status,
                long totalBookings,
                long singleBookings,
                long recurringPackages,
                long recurringSessions,
                // Giữ đúng tên "isFrequent" trong JSON cho frontend
                @JsonProperty("isFrequent") boolean isFrequent) {
}

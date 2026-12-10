
package com.smashflow.backend.modules.chatbot.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

public record ChatbotCourtCardResponse(

        // Thông tin sân
        Long id,
        String name,
        String courtType,
        String imageUrl,
        String description,
        String status,

        // Giá thuê theo cấu hình của sân
        BigDecimal priceNormalHour,
        BigDecimal pricePeakHour,

        // Thông tin lịch trống
        Boolean available,
        LocalDate date,
        LocalTime startTime,
        LocalTime endTime,

        // Tổng giá của khoảng thời gian người dùng yêu cầu
        BigDecimal totalPrice,
        String currency

) {
}

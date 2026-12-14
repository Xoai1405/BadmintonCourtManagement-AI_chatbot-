
package com.smashflow.backend.modules.chatbot.tool;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.smashflow.backend.modules.court.dto.response.CourtAvailabilityResponse;
import com.smashflow.backend.modules.court.dto.response.CourtResponse;
import com.smashflow.backend.modules.court.dto.response.TimeSlotResponse;
import com.smashflow.backend.modules.court.model.enums.CourtStatus;
import com.smashflow.backend.modules.court.model.enums.CourtType;
import com.smashflow.backend.modules.booking.single.model.enums.SlotStatus;
import com.smashflow.backend.modules.court.service.CourtService;
import com.smashflow.backend.modules.pricing.service.PricingService;

@Service
public class ChatbotToolService {

        private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

        private final CourtService courtService;
        private final PricingService pricingService;

        public ChatbotToolService(
                        CourtService courtService,
                        PricingService pricingService) {
                this.courtService = courtService;
                this.pricingService = pricingService;
        }

        /**
         * Function 1:
         * Tìm các sân đang hoạt động theo loại sân.
         *
         * courtType có thể null để tìm tất cả loại sân.
         */
        public Map<String, Object> searchActiveCourts(
                        String courtType) {

                CourtType requestedType = parseCourtType(courtType);

                // 1. Lấy tất cả sân từ CourtService
                List<CourtResponse> courts = courtService.getAllCourts();

                // 2. Lọc sân ACTIVE và loại sân nếu có yêu cầu
                List<CourtResponse> filteredCourts = courts.stream()
                                .filter(court -> court.status() == CourtStatus.ACTIVE)
                                .filter(court -> requestedType == null
                                                || court.courtType() == requestedType)
                                .toList();

                // 3. Chuyển dữ liệu sân thành JSON-friendly Map
                List<Map<String, Object>> courtResults = filteredCourts.stream()
                                .map(this::toCourtInfo)
                                .toList();

                // 4. Chuẩn bị kết quả
                Map<String, Object> result = new LinkedHashMap<>();

                result.put("success", true);
                result.put("totalCourts", courtResults.size());
                result.put("courts", courtResults);

                if (requestedType != null) {
                        result.put("courtType", requestedType.name());
                } else {
                        result.put("courtType", "ALL");
                }

                if (courtResults.isEmpty()) {
                        result.put(
                                        "message",
                                        "Không tìm thấy sân đang hoạt động phù hợp.");
                }

                return result;
        }

        /**
         * Function 2:
         * Kiểm tra các sân còn trống trong khoảng thời gian yêu cầu.
         */
        public Map<String, Object> findAvailableCourts(
                        LocalDate date,
                        String courtType,
                        LocalTime startTime,
                        LocalTime endTime) {

                // 1. Validate input
                validateAvailabilityRequest(date, startTime, endTime);

                CourtType requestedType = parseCourtType(courtType);

                // 2. Lấy danh sách sân đang hoạt động
                List<CourtResponse> activeCourts = courtService.getAllCourts()
                                .stream()
                                .filter(court -> court.status() == CourtStatus.ACTIVE)
                                .filter(court -> requestedType == null
                                                || court.courtType() == requestedType)
                                .toList();

                List<Map<String, Object>> availableCourts = new ArrayList<>();

                // Số slot cần kiểm tra trong khoảng thời gian yêu cầu
                long expectedSlotCount = Duration.between(startTime, endTime).toMinutes() / 30;

                // 3. Kiểm tra lịch từng sân
                for (CourtResponse court : activeCourts) {

                        CourtAvailabilityResponse availability = courtService.getAvailability(
                                        court.id(),
                                        date);

                        // 4. Lọc các slot nằm trong khoảng thời gian yêu cầu
                        List<TimeSlotResponse> requestedSlots = availability.slots().stream()
                                        .filter(slot -> !slot.startTime().isBefore(startTime)
                                                        && !slot.endTime().isAfter(endTime))
                                        .toList();

                        // 5. Đảm bảo toàn bộ khoảng thời gian được bao phủ
                        try {
                            validateSlotCoverage(requestedSlots, startTime, endTime, expectedSlotCount);
                        } catch (IllegalArgumentException outsideHours) {
                            continue; // A court with different hours must not hide other available courts.
                        }

                        // 6. Kiểm tra tất cả slot đều AVAILABLE
                        boolean isFullyAvailable = requestedSlots.stream()
                                        .allMatch(slot -> slot.status() == SlotStatus.AVAILABLE);

                        if (!isFullyAvailable) {
                                continue;
                        }

                        // 7. Tính tổng tiền bằng PricingService
                        BigDecimal totalPrice = pricingService.calculateCourtPrice(
                                        court.courtType(),
                                        startTime,
                                        endTime);

                        // 8. Tạo thông tin sân có thể đặt
                        Map<String, Object> courtInfo = toCourtInfo(court);

                        courtInfo.put("available", true);
                        courtInfo.put("date", date.toString());
                        courtInfo.put("startTime", startTime.toString());
                        courtInfo.put("endTime", endTime.toString());
                        courtInfo.put("totalPrice", totalPrice);
                        courtInfo.put("currency", "VND");

                        availableCourts.add(courtInfo);
                }

                // 9. Trả kết quả tổng hợp
                Map<String, Object> result = new LinkedHashMap<>();

                result.put("success", true);
                result.put("date", date.toString());
                result.put("courtType",
                                requestedType == null ? "ALL" : requestedType.name());
                result.put("startTime", startTime.toString());
                result.put("endTime", endTime.toString());
                result.put("totalSlotsChecked", expectedSlotCount);
                result.put("totalCourtsChecked", activeCourts.size());
                result.put("totalAvailableCourts", availableCourts.size());
                result.put("availableCourts", availableCourts);

                if (availableCourts.isEmpty()) {
                        result.put(
                                        "message",
                                        "Không tìm thấy sân còn trống trong khoảng thời gian yêu cầu.");
                }

                return result;
        }

        /**
         * Validate ngày và khung giờ yêu cầu.
         */
        private void validateAvailabilityRequest(
                        LocalDate date,
                        LocalTime startTime,
                        LocalTime endTime) {

                if (date == null || startTime == null || endTime == null) {
                        throw new IllegalArgumentException(
                                        "Ngày, giờ bắt đầu và giờ kết thúc là bắt buộc.");
                }

                LocalDate today = LocalDate.now(BUSINESS_ZONE);

                if (date.isBefore(today)) {
                        throw new IllegalArgumentException(
                                        "Ngày kiểm tra lịch không được nằm trong quá khứ.");
                }

                if (!startTime.isBefore(endTime)) {
                        throw new IllegalArgumentException(
                                        "Giờ bắt đầu phải trước giờ kết thúc.");
                }

                // Chỉ hỗ trợ slot bắt đầu/kết thúc theo mốc 30 phút.
                if (!isValidSlotBoundary(startTime)
                                || !isValidSlotBoundary(endTime)) {

                        throw new IllegalArgumentException(
                                        "Giờ bắt đầu và kết thúc phải theo mốc 30 phút.");
                }

                long durationMinutes = Duration.between(startTime, endTime).toMinutes();

                if (durationMinutes % 30 != 0) {
                        throw new IllegalArgumentException(
                                        "Khoảng thời gian phải là bội số của 30 phút.");
                }
        }

        /**
         * Kiểm tra thời gian có nằm đúng mốc 30 phút không.
         */
        private boolean isValidSlotBoundary(LocalTime time) {

                return time.getSecond() == 0
                                && time.getNano() == 0
                                && (time.getMinute() == 0
                                                || time.getMinute() == 30);
        }

        /**
         * Đảm bảo CourtService trả đủ các slot cần kiểm tra.
         *
         * Nếu không đủ slot, có thể khung giờ nằm ngoài
         * giờ hoạt động hoặc không khớp lưới slot của hệ thống.
         */
        private void validateSlotCoverage(
                        List<TimeSlotResponse> slots,
                        LocalTime startTime,
                        LocalTime endTime,
                        long expectedSlotCount) {

                if (slots.size() != expectedSlotCount || slots.isEmpty()) {
                        throw new IllegalArgumentException(
                                        "Khung giờ yêu cầu nằm ngoài giờ hoạt động "
                                                        + "hoặc không phù hợp với lịch sân.");
                }

                if (!slots.get(0).startTime().equals(startTime)
                                || !slots.get(slots.size() - 1).endTime().equals(endTime)) {

                        throw new IllegalArgumentException(
                                        "Không thể kiểm tra đầy đủ khung giờ yêu cầu.");
                }

                // Kiểm tra các slot liên tiếp, không bị thiếu khoảng thời gian
                for (int i = 1; i < slots.size(); i++) {

                        if (!slots.get(i - 1).endTime()
                                        .equals(slots.get(i).startTime())) {

                                throw new IllegalArgumentException(
                                                "Lịch sân chứa khoảng thời gian không liên tục.");
                        }
                }
        }

        /**
         * Chuyển CourtType từ AI thành enum của Backend.
         */
        private CourtType parseCourtType(String courtType) {

                if (!StringUtils.hasText(courtType)) {
                        return null;
                }

                try {
                        return CourtType.valueOf(
                                        courtType.trim().toUpperCase(Locale.ROOT));

                } catch (IllegalArgumentException ex) {

                        throw new IllegalArgumentException(
                                        "Loại sân không hợp lệ: " + courtType);
                }
        }

        /**
         * Chuyển CourtResponse thành dữ liệu trả cho AI Model.
         */
        private Map<String, Object> toCourtInfo(
                        CourtResponse court) {

                Map<String, Object> info = new LinkedHashMap<>();

                info.put("courtId", court.id());
                info.put("name", court.name());
                info.put("courtType", court.courtType().name());
                info.put("description", court.description());
                info.put("imageUrl", court.imageUrl());
                info.put("priceNormalHour", court.priceNormalHour());
                info.put("pricePeakHour", court.pricePeakHour());

                return info;
        }
}


package com.smashflow.backend.modules.chatbot.tool;

import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelToolDefinition;

@Component
public class ChatbotToolDefinitions {

    private static final List<String> COURT_TYPES = List.of(
            "STANDARD_OUTDOOR",
            "STANDARD_INDOOR",
            "VIP_INDOOR");

    /**
     * Trả về các function mà AI được phép sử dụng.
     */
    public List<ChatModelToolDefinition> getTools() {

        return List.of(
                searchActiveCourts(),
                findAvailableCourts(), updateBookingDraft(),
                catalogTool("requestSupportHandoff", "Chuyển tiếp liên hệ nhân viên khi không có thông tin chính thức hoặc khách cần hỗ trợ thêm. Không gửi tin nhắn."),
                catalogTool("searchActiveServices", "Tra dịch vụ hoạt động và đơn giá thật. Tồn kho chưa được quản lý, không khẳng định còn hàng."),
                catalogTool("searchActiveDiscounts", "Tra các mốc chiết khấu gói đang hoạt động. Không phải mã giảm giá; giá áp dụng lấy từ preview gói."));
    }

    /**
     * Function 1: Tìm danh sách sân đang hoạt động.
     *
     * courtType là tham số tùy chọn.
     */
    private ChatModelToolDefinition searchActiveCourts() {

        Map<String, Object> parameters = Map.of(
                "type", "object",
                "properties", Map.of(
                        "courtType", Map.of(
                                "type", "string",
                                "enum", COURT_TYPES,
                                "description", "Loại sân cần tìm. "
                                        + "Có thể bỏ qua để tìm tất cả loại sân.")),
                "required", List.of(),
                "additionalProperties", false);

        return new ChatModelToolDefinition(
                "searchActiveCourts",
                "Tìm các sân cầu lông đang hoạt động trên SmashFlow. "
                        + "Có thể lọc theo loại sân nếu người dùng yêu cầu.",
                parameters,
                false);
    }

    /**
     * Function 2: Tìm các sân còn trống trong một khoảng thời gian.
     */
    private ChatModelToolDefinition findAvailableCourts() {

        Map<String, Object> parameters = Map.of(
                "type", "object",
                "properties", Map.of(
                        "date", Map.of(
                                "type", "string",
                                "description", "Ngày cần kiểm tra theo định dạng YYYY-MM-DD."),
                        "startTime", Map.of(
                                "type", "string",
                                "description", "Giờ bắt đầu theo định dạng HH:mm."),
                        "endTime", Map.of(
                                "type", "string",
                                "description", "Giờ kết thúc theo định dạng HH:mm."),
                        "courtType", Map.of(
                                "type", "string",
                                "enum", COURT_TYPES,
                                "description", "Loại sân cần tìm. Có thể bỏ qua.")),
                "required", List.of(
                        "date",
                        "startTime",
                        "endTime"),
                "additionalProperties", false);

        return new ChatModelToolDefinition(
                "findAvailableCourts",
                "Kiểm tra các sân cầu lông đang hoạt động "
                        + "và còn trống trong ngày, giờ người dùng yêu cầu. "
                        + "Chỉ gọi khi đã có đủ ngày, giờ bắt đầu và giờ kết thúc.",
                parameters,
                false);
    }
    private ChatModelToolDefinition updateBookingDraft() {
        return new ChatModelToolDefinition("updateBookingDraft",
            "Ghi nhận hoặc sửa thông tin đặt sân khách cung cấp. Chỉ gửi các trường thay đổi; null xóa trường. Không tạo booking. cancel=true hủy nháp.",
            Map.of("type", "object", "properties", Map.of(
                "type", Map.of("type", "string", "enum", List.of("SINGLE", "RECURRING")),
                "courtId", Map.of("type", List.of("integer", "null")),
                "bookingDate", Map.of("type", List.of("string", "null"), "description", "YYYY-MM-DD"),
                "startTime", Map.of("type", List.of("string", "null"), "description", "HH:mm"),
                "endTime", Map.of("type", List.of("string", "null"), "description", "HH:mm"),
                "startDate", Map.of("type", List.of("string", "null"), "description", "YYYY-MM-DD"),
                "endDate", Map.of("type", List.of("string", "null"), "description", "YYYY-MM-DD"),
                "daysOfWeek", Map.of("type", "array", "maxItems", 7, "items", Map.of("type", "string", "enum", List.of("MON", "TUE", "WES", "THU", "FRI", "SAT", "SUN"))),
                "cancel", Map.of("type", "boolean")), "additionalProperties", false), false);
    }    private ChatModelToolDefinition catalogTool(String name, String description) {
        return new ChatModelToolDefinition(name, description, Map.of("type", "object", "properties", Map.of(), "additionalProperties", false), false);
    }}

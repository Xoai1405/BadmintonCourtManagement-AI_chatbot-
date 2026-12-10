package com.smashflow.backend.modules.chatbot.service;

import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;
import com.smashflow.backend.modules.chatbot.dto.*;
import com.smashflow.backend.modules.chatbot.tool.ChatbotToolService;

@Service
@RequiredArgsConstructor
public class BookingDraftService {
    private final ChatbotToolService tools;
    private final com.smashflow.backend.modules.booking.recurring.service.RecurringBookingService recurring;

    public BookingDraft update(BookingDraft current, Map<String, Object> patch) {
        try {
            return updateFields(current, patch);
        } catch (DateTimeException ex) {
            throw new IllegalArgumentException("Ngày hoặc giờ không đúng định dạng (YYYY-MM-DD, HH:mm).", ex);
        }
    }

    private BookingDraft updateFields(BookingDraft current, Map<String, Object> patch) {
        if (Boolean.TRUE.equals(patch.get("cancel"))) return null;
        Map<String, Object> values = new HashMap<>();
        if (current != null && !patch.containsKey("type")) values.putAll(asMap(current));
        else if (current != null && Objects.equals(current.type(), patch.get("type"))) values.putAll(asMap(current));
        values.putAll(patch);
        String type = string(values, "type");
        if (type == null) type = "SINGLE";
        if (!List.of("SINGLE", "RECURRING").contains(type)) throw new IllegalArgumentException("Loại booking không hợp lệ.");
        Long courtId = values.get("courtId") == null ? null : Long.valueOf(values.get("courtId").toString());
        if (courtId != null && courtId <= 0) throw new IllegalArgumentException("Sân không hợp lệ.");
        String date = string(values, "bookingDate");
        if (date != null && LocalDate.parse(date).isBefore(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))))
            throw new IllegalArgumentException("Ngày đặt không được trong quá khứ.");
        String start = time(values, "startTime"), end = time(values, "endTime");
        if (start != null && end != null && !LocalTime.parse(start).isBefore(LocalTime.parse(end)))
            throw new IllegalArgumentException("Giờ kết thúc phải sau giờ bắt đầu.");
        if (type.equals("RECURRING")) {
            String from = string(values, "startDate"), to = string(values, "endDate");
            if (from != null && LocalDate.parse(from).isBefore(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))))
                throw new IllegalArgumentException("Ngày bắt đầu không được trong quá khứ.");
            if (to != null) LocalDate.parse(to);
            if (from != null && to != null && LocalDate.parse(from).isAfter(LocalDate.parse(to)))
                throw new IllegalArgumentException("Ngày kết thúc phải từ ngày bắt đầu trở đi.");
            List<String> days = new ArrayList<>();
            if (values.get("daysOfWeek") instanceof List<?> raw) {
                if (raw.size() > 7) throw new IllegalArgumentException("Tối đa 7 thứ.");
                for (Object day : raw) {
                    String name = day.toString();
                    com.smashflow.backend.modules.court.model.DayOfWeek.valueOf(name);
                    if (!days.contains(name)) days.add(name);
                }
            }
            return new BookingDraft(type, courtId, null, start, end, from, to, days);
        }
        return new BookingDraft(type, courtId, date, start, end, null, null, List.of());
    }

    public Map<String, Object> asMap(BookingDraft d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", d.type()); m.put("courtId", d.courtId()); m.put("bookingDate", d.bookingDate());
        m.put("startTime", d.startTime()); m.put("endTime", d.endTime());
        m.put("startDate", d.startDate()); m.put("endDate", d.endDate()); m.put("daysOfWeek", d.daysOfWeek());
        return m;
    }

    public BookingPreview preview(BookingDraft d) {
        if (d == null) return null;
        List<String> missing = new ArrayList<>();
        if (d.courtId() == null) missing.add("courtId");
        if ("RECURRING".equals(d.type())) {
            if (d.startDate() == null) missing.add("startDate");
            if (d.endDate() == null) missing.add("endDate");
            if (d.daysOfWeek().isEmpty()) missing.add("daysOfWeek");
        } else if (d.bookingDate() == null) missing.add("bookingDate");
        if (d.startTime() == null) missing.add("startTime");
        if (d.endTime() == null) missing.add("endTime");
        if (!missing.isEmpty()) return new BookingPreview("COLLECTING", missing, "Vui lòng bổ sung thông tin.", Map.of());
        try {
            if ("RECURRING".equals(d.type())) return recurringPreview(d);
            var result = tools.findAvailableCourts(LocalDate.parse(d.bookingDate()), null,
                    LocalTime.parse(d.startTime()), LocalTime.parse(d.endTime()));
            var courts = (List<?>) result.get("availableCourts");
            for (Object item : courts) {
                if (item instanceof Map<?, ?> court && Objects.equals(((Number)court.get("courtId")).longValue(), d.courtId())) {
                    if (!LocalDateTime.of(LocalDate.parse(d.bookingDate()), LocalTime.parse(d.startTime()))
                            .isAfter(LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"))))
                        throw new IllegalArgumentException("Khung giờ đã qua.");
                    Map<String, Object> details = new LinkedHashMap<>();
                    court.forEach((k,v) -> details.put(k.toString(), v));
                    return new BookingPreview("READY", List.of(), "Kiểm tra thông tin trước khi tiếp tục đặt sân.", details);
                }
            }
            return new BookingPreview("CONFLICT", List.of(), "Sân không còn trống hoặc không hoạt động. Vui lòng chọn lại.", Map.of());
        } catch (IllegalArgumentException | com.smashflow.backend.common.exception.ResourceNotFoundException ex) {
            return new BookingPreview("CONFLICT", List.of(), ex.getMessage(), Map.of());
        }
    }

    private BookingPreview recurringPreview(BookingDraft d) {
        var from = LocalDate.parse(d.startDate());
        var to = LocalDate.parse(d.endDate());
        if (to.isAfter(from.plusYears(2))) throw new IllegalArgumentException("Vui lòng chọn chu kỳ tối đa 2 năm.");
        var request = new com.smashflow.backend.modules.booking.recurring.dto.request.RecurringBookingPreviewRequest(
            d.courtId(), LocalTime.parse(d.startTime()), LocalTime.parse(d.endTime()),
            d.daysOfWeek().stream().map(com.smashflow.backend.modules.court.model.DayOfWeek::valueOf).toList(), from, to);
        var result = recurring.previewRecurringBooking(request);
        if (result.totalSessions() == 0) throw new IllegalArgumentException("Chu kỳ không có buổi phù hợp.");
        List<Map<String, Object>> conflicts = result.conflictingSlotList().stream().map(c -> Map.<String,Object>of(
            "date", c.date().toString(), "dayOfWeek", c.dayOfWeek(), "startTime", c.startTime().toString(), "endTime", c.endTime().toString())).toList();
        Map<String, Object> details = Map.of("totalSessions", result.totalSessions(), "discountPercent", result.discountPercent(),
            "totalPrice", result.totalPrice(), "conflicts", conflicts);
        return new BookingPreview(conflicts.isEmpty() ? "READY" : "CONFLICT", List.of(),
            conflicts.isEmpty() ? "Kiểm tra thông tin rồi tiếp tục đặt gói." : "Có buổi trùng lịch. Vui lòng sửa lịch hoặc mở form để chỉnh tiếp.", details);
    }

    private String string(Map<String, Object> values, String key) {
        Object value = values.get(key);
        return value == null || value.toString().isBlank() ? null : value.toString().trim();
    }
    private String time(Map<String, Object> values, String key) {
        String value = string(values, key);
        if (value == null) return null;
        LocalTime t = LocalTime.parse(value);
        if (t.getSecond() != 0 || t.getNano() != 0 || t.getMinute() % 30 != 0)
            throw new IllegalArgumentException("Giờ phải theo mốc 30 phút.");
        return t.toString();
    }
}

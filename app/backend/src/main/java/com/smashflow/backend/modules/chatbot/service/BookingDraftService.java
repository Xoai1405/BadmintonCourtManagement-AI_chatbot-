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

    public BookingDraft update(BookingDraft current, Map<String, Object> patch) {
        if (Boolean.TRUE.equals(patch.get("cancel"))) return null;
        Map<String, Object> values = new HashMap<>();
        if (current != null && !patch.containsKey("type")) values.putAll(asMap(current));
        else if (current != null && Objects.equals(current.type(), patch.get("type"))) values.putAll(asMap(current));
        values.putAll(patch);
        String type = string(values, "type");
        if (type == null) type = "SINGLE";
        if (!type.equals("SINGLE")) throw new IllegalArgumentException("Chỉ hỗ trợ đặt lẻ trong bản nháp này.");
        Long courtId = values.get("courtId") == null ? null : Long.valueOf(values.get("courtId").toString());
        if (courtId != null && courtId <= 0) throw new IllegalArgumentException("Sân không hợp lệ.");
        String date = string(values, "bookingDate");
        if (date != null && LocalDate.parse(date).isBefore(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))))
            throw new IllegalArgumentException("Ngày đặt không được trong quá khứ.");
        String start = time(values, "startTime"), end = time(values, "endTime");
        if (start != null && end != null && !LocalTime.parse(start).isBefore(LocalTime.parse(end)))
            throw new IllegalArgumentException("Giờ kết thúc phải sau giờ bắt đầu.");
        return new BookingDraft(type, courtId, date, start, end, null, null, List.of());
    }

    public Map<String, Object> asMap(BookingDraft d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", d.type()); m.put("courtId", d.courtId()); m.put("bookingDate", d.bookingDate());
        m.put("startTime", d.startTime()); m.put("endTime", d.endTime());
        return m;
    }

    public BookingPreview preview(BookingDraft d) {
        if (d == null) return null;
        List<String> missing = new ArrayList<>();
        if (d.courtId() == null) missing.add("courtId");
        if (d.bookingDate() == null) missing.add("bookingDate");
        if (d.startTime() == null) missing.add("startTime");
        if (d.endTime() == null) missing.add("endTime");
        if (!missing.isEmpty()) return new BookingPreview("COLLECTING", missing, "Vui lòng bổ sung thông tin.", Map.of());
        try {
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
        } catch (IllegalArgumentException ex) {
            return new BookingPreview("CONFLICT", List.of(), ex.getMessage(), Map.of());
        }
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

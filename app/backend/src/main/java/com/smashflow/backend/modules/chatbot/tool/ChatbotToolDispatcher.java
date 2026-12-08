
package com.smashflow.backend.modules.chatbot.tool;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.smashflow.backend.modules.chatbot.dto.GeminiChatResponse.FunctionCall;

@Component
public class ChatbotToolDispatcher {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private final ChatbotToolService chatbotToolService;

    public ChatbotToolDispatcher(
            ChatbotToolService chatbotToolService) {
        this.chatbotToolService = chatbotToolService;
    }

    /**
     * Nhận FunctionCall từ Gemini và điều phối
     * đến function tương ứng trong Backend.
     */
    public Map<String, Object> dispatch(
            FunctionCall functionCall) {

        if (functionCall == null) {
            throw new IllegalArgumentException(
                    "Function call must not be null");
        }

        String functionName = functionCall.name();

        if (!StringUtils.hasText(functionName)) {
            throw new IllegalArgumentException(
                    "Function name must not be empty");
        }

        Map<String, Object> args = functionCall.args() == null
                ? Map.of()
                : functionCall.args();

        // Chỉ cho phép các function được khai báo
        return switch (functionName) {

            case "searchActiveCourts" -> {

                String courtType = optionalString(
                        args,
                        "courtType");

                yield chatbotToolService.searchActiveCourts(
                        courtType);
            }

            case "findAvailableCourts" -> {

                LocalDate date = parseDate(
                        requiredString(args, "date"));

                LocalTime startTime = parseTime(
                        requiredString(args, "startTime"));

                LocalTime endTime = parseTime(
                        requiredString(args, "endTime"));

                String courtType = optionalString(
                        args,
                        "courtType");

                yield chatbotToolService.findAvailableCourts(
                        date,
                        courtType,
                        startTime,
                        endTime);
            }

            default -> throw new IllegalArgumentException(
                    "Unsupported chatbot function: " + functionName);
        };
    }

    /**
     * Lấy tham số String bắt buộc.
     */
    private String requiredString(
            Map<String, Object> args,
            String key) {

        Object value = args.get(key);

        if (!(value instanceof String stringValue)
                || !StringUtils.hasText(stringValue)) {

            throw new IllegalArgumentException(
                    "Missing or invalid required parameter: " + key);
        }

        return stringValue.trim();
    }

    /**
     * Lấy tham số String tùy chọn.
     */
    private String optionalString(
            Map<String, Object> args,
            String key) {

        Object value = args.get(key);

        if (value == null) {
            return null;
        }

        if (!(value instanceof String stringValue)) {
            throw new IllegalArgumentException(
                    "Invalid parameter type: " + key);
        }

        return StringUtils.hasText(stringValue)
                ? stringValue.trim()
                : null;
    }

    /**
     * Chuyển String thành LocalDate.
     * Format bắt buộc: yyyy-MM-dd.
     */
    private LocalDate parseDate(String value) {

        if (!value.matches("\\d{4}-\\d{2}-\\d{2}")) {
            throw new IllegalArgumentException(
                    "Date must follow yyyy-MM-dd format");
        }

        try {
            return LocalDate.parse(value);

        } catch (DateTimeParseException ex) {

            throw new IllegalArgumentException(
                    "Invalid date: " + value,
                    ex);
        }
    }

    /**
     * Chuyển String thành LocalTime.
     * Format bắt buộc: HH:mm.
     */
    private LocalTime parseTime(String value) {

        if (!value.matches("\\d{2}:\\d{2}")) {
            throw new IllegalArgumentException(
                    "Time must follow HH:mm format");
        }

        try {
            return LocalTime.parse(
                    value,
                    TIME_FORMATTER);

        } catch (DateTimeParseException ex) {

            throw new IllegalArgumentException(
                    "Invalid time: " + value,
                    ex);
        }
    }
}

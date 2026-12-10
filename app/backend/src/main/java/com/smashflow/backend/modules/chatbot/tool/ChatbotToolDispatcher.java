
package com.smashflow.backend.modules.chatbot.tool;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Map;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelToolCall;

@Component
public class ChatbotToolDispatcher {

        private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

        private final ChatbotToolService chatbotToolService;
        private final ChatbotCatalogService catalog;

        public ChatbotToolDispatcher(
                        ChatbotToolService chatbotToolService, ChatbotCatalogService catalog) {
                this.chatbotToolService = chatbotToolService;
                this.catalog = catalog;
        }

        /**
         * Nhận Function Call trung lập và điều phối
         * đến function tương ứng trong Backend.
         */
        public Map<String, Object> dispatch(
                        ChatModelToolCall toolCall) {

                if (toolCall == null) {
                        throw new IllegalArgumentException(
                                        "Tool call must not be null");
                }

                String functionName = toolCall.name();

                if (!StringUtils.hasText(functionName)) {
                        throw new IllegalArgumentException(
                                        "Function name must not be empty");
                }

                Map<String, Object> args = toolCall.arguments() == null
                                ? Map.of()
                                : toolCall.arguments();

                // Chỉ cho phép những function đã được Backend định nghĩa.
                return switch (functionName) {
                        case "searchActiveServices" -> catalog.services();
                        case "searchActiveDiscounts" -> catalog.discounts();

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

package com.smashflow.backend.modules.chatbot.dto;

import java.util.List;

/** Client-carried intent only. Availability and prices must always be rechecked. */
public record BookingDraft(@jakarta.validation.constraints.Pattern(regexp="SINGLE|RECURRING") String type,
        @jakarta.validation.constraints.Positive Long courtId, @jakarta.validation.constraints.Size(max=10) String bookingDate,
        @jakarta.validation.constraints.Size(max=8) String startTime, @jakarta.validation.constraints.Size(max=8) String endTime,
        @jakarta.validation.constraints.Size(max=10) String startDate, @jakarta.validation.constraints.Size(max=10) String endDate,
        @jakarta.validation.constraints.Size(max=7) List<@jakarta.validation.constraints.NotNull String> daysOfWeek) {
    public BookingDraft {
        daysOfWeek = daysOfWeek == null ? List.of() : List.copyOf(daysOfWeek);
    }
}

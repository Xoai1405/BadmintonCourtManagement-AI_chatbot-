package com.smashflow.backend.modules.chatbot.dto.response;
import java.util.List;
import com.smashflow.backend.modules.chatbot.dto.*;
public record ChatbotResponse(String reply, List<ChatbotCourtCardResponse> courts,
        BookingDraft bookingDraft, BookingPreview bookingPreview, List<String> actions, SupportHandoff supportHandoff) {
    public ChatbotResponse {
        courts = courts == null ? List.of() : List.copyOf(courts);
        actions = actions == null ? List.of() : List.copyOf(actions);
    }
    public ChatbotResponse(String reply, List<ChatbotCourtCardResponse> courts) {
        this(reply, courts, null, null, List.of(), null);
    }
    public ChatbotResponse(String reply) { this(reply, List.of()); }
    public ChatbotResponse withSupport(SupportHandoff support) {
        return new ChatbotResponse(reply, courts, bookingDraft, bookingPreview, actions, support);
    }}

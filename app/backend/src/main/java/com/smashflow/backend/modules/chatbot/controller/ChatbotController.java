
package com.smashflow.backend.modules.chatbot.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.smashflow.backend.modules.chatbot.dto.request.ChatbotRequest;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import com.smashflow.backend.modules.chatbot.service.GuestChatLimit;
import com.smashflow.backend.modules.chatbot.service.ChatbotService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/chatbot")
@RequiredArgsConstructor
public class ChatbotController {

    private final GuestChatLimit limit;
    private final ChatbotService chatbotService;
    private final com.smashflow.backend.modules.chatbot.service.ChatbotSupportService supportService;
    @org.springframework.web.bind.annotation.GetMapping("/support")
    public com.smashflow.backend.modules.chatbot.dto.SupportHandoff support() { return supportService.get("CONTACT_INFO"); }

    /**
     * API chat chính thức dành cho khách hàng.
     */
    @PostMapping("/chat")
    public ResponseEntity<?> chat(
            @CookieValue(name = "sf_chat", required = false) String session,
            HttpServletRequest http, HttpServletResponse response,
            @Valid @RequestBody ChatbotRequest request) {
        // Validated actions and direct support requests bypass the model.
        if (http.getUserPrincipal() == null && request.action() == null
                && !supportService.requested(request.message())) {
            if (session == null || !session.matches("[a-f0-9-]{36}")) {
                session = UUID.randomUUID().toString();
                Cookie cookie = new Cookie("sf_chat", session);
                cookie.setHttpOnly(true);
                cookie.setSecure(http.isSecure());
                cookie.setPath("/api/v1/chatbot");
                cookie.setAttribute("SameSite", "Lax");
                response.addCookie(cookie);
            }
            if (!limit.reserve(session, http.getRemoteAddr(), Instant.now())) {
                return ResponseEntity.status(429).body(Map.of("message",
                        "Bạn đã đạt giới hạn chat miễn phí. Vui lòng đăng nhập hoặc thử lại sau."));
            }
        }
        return ResponseEntity.ok(chatbotService.chatWithTools(
                request.message(),
                request.history(), request.bookingDraft(), request.action(), request.courtId()));
    }
}

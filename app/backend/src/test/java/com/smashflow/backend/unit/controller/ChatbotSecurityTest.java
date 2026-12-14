package com.smashflow.backend.unit.controller;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import com.smashflow.backend.common.config.SecurityConfig;
import com.smashflow.backend.modules.chatbot.controller.ChatbotController;
import com.smashflow.backend.modules.chatbot.service.*;
import com.smashflow.backend.modules.chatbot.dto.SupportHandoff;
import com.smashflow.backend.modules.identity.auth.service.JwtService;

@WebMvcTest(ChatbotController.class)
@Import(SecurityConfig.class)
class ChatbotSecurityTest {
    @Autowired MockMvc mvc;
    @MockitoBean ChatbotService chatbot;
    @MockitoBean ChatbotSupportService support;
    @MockitoBean JwtService jwt;
    @MockitoBean UserDetailsService users;
    @Test void guestsAndCustomersCanChatButStaffCannot() throws Exception {
        String url = "/api/v1/chatbot/chat";
        String body = "{\"message\":\"Xin chào\"}";
        mvc.perform(post(url).contentType("application/json").content(body)).andExpect(status().isOk());
        mvc.perform(post(url).with(user("customer").roles("CUSTOMER")).contentType("application/json").content(body))
            .andExpect(status().isOk());
        mvc.perform(post(url).with(user("staff").roles("STAFF")).contentType("application/json").content(body))
            .andExpect(status().isForbidden());
    }

    @Test void supportIsAvailableToGuestsAndCustomers() throws Exception {
        mvc.perform(get("/api/v1/chatbot/support")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/chatbot/support").with(user("manager").roles("MANAGER"))).andExpect(status().isForbidden());
        when(support.get("CONTACT_INFO")).thenReturn(new SupportHandoff("AVAILABLE", "CONTACT_INFO", "support@example.com", null));
        mvc.perform(get("/api/v1/chatbot/support").with(user("customer").roles("CUSTOMER")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.email").value("support@example.com"));
    }
}

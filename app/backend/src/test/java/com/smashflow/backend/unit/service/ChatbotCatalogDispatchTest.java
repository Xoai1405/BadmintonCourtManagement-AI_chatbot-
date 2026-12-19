package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.smashflow.backend.modules.booking.addon.dto.response.ServiceResponse;
import com.smashflow.backend.modules.booking.addon.enums.Category;
import com.smashflow.backend.modules.booking.addon.enums.ServiceStatus;
import com.smashflow.backend.modules.booking.addon.service.ServiceCatalogService;
import com.smashflow.backend.modules.chatbot.ai.dto.ChatModelToolCall;
import com.smashflow.backend.modules.chatbot.tool.ChatbotCatalogService;
import com.smashflow.backend.modules.chatbot.tool.ChatbotToolDispatcher;
import com.smashflow.backend.modules.chatbot.tool.ChatbotToolService;
import com.smashflow.backend.modules.pricing.dto.response.DiscountConfigResponse;
import com.smashflow.backend.modules.pricing.model.enums.DiscountStatus;
import com.smashflow.backend.modules.pricing.service.DiscountConfigService;

/** UF28.1 services, UF28.2 discounts (ChatbotCatalogService); UF28.3 dispatch (ChatbotToolDispatcher). */
class ChatbotCatalogDispatchTest {

    private final ServiceCatalogService serviceCatalog = mock(ServiceCatalogService.class);
    private final DiscountConfigService discountService = mock(DiscountConfigService.class);
    private final ChatbotToolService toolService = mock(ChatbotToolService.class);
    private final ChatbotCatalogService catalog = new ChatbotCatalogService(serviceCatalog, discountService);

    @Test
    @DisplayName("UF28.1-UTCID01: Chỉ trả dịch vụ ACTIVE và không khẳng định tồn kho")
    void services_onlyActive() {
        when(serviceCatalog.list()).thenReturn(List.of(
                new ServiceResponse(1L, "Nước suối", Category.DRINK, new BigDecimal("10000"), ServiceStatus.ACTIVE),
                new ServiceResponse(2L, "Vợt", Category.RACKET_RENTAL, new BigDecimal("50000"), ServiceStatus.OUT_OF_STOCK)));

        Map<String, Object> res = catalog.services();

        List<?> items = (List<?>) res.get("services");
        assertEquals(1, items.size());
        Map<?, ?> first = (Map<?, ?>) items.get(0);
        assertEquals("Nước suối", first.get("name"));
        assertEquals("UNKNOWN", first.get("stockStatus"));
    }

    @Test
    @DisplayName("UF28.2-UTCID01: Chỉ trả mốc chiết khấu ACTIVE")
    void discounts_onlyActive() {
        when(discountService.getAllConfigs()).thenReturn(List.of(
                new DiscountConfigResponse(1L, 3, new BigDecimal("10"), DiscountStatus.ACTIVE),
                new DiscountConfigResponse(2L, 6, new BigDecimal("15"), DiscountStatus.INACTIVE)));

        List<?> items = (List<?>) catalog.discounts().get("discounts");

        assertEquals(1, items.size());
        assertEquals(3, ((Map<?, ?>) items.get(0)).get("minMonths"));
    }

    @Test
    @DisplayName("UF28.3-UTCID01: Từ chối function không nằm trong allow-list")
    void dispatch_rejectsUnknownFunction() {
        ChatbotCatalogService catalogMock = mock(ChatbotCatalogService.class);
        ChatbotToolDispatcher dispatcher = new ChatbotToolDispatcher(toolService, catalogMock);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> dispatcher.dispatch(new ChatModelToolCall("call-001", "deleteAllBookings", Map.of())));
        assertEquals("Unsupported chatbot function: deleteAllBookings", ex.getMessage());
        verifyNoInteractions(toolService, catalogMock);
    }
}

package com.smashflow.backend.unit.service;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import com.smashflow.backend.modules.chatbot.tool.*;
import com.smashflow.backend.modules.booking.addon.service.ServiceCatalogService;
import com.smashflow.backend.modules.booking.addon.dto.response.ServiceResponse;
import com.smashflow.backend.modules.booking.addon.enums.*;
import com.smashflow.backend.modules.pricing.service.DiscountConfigService;
import com.smashflow.backend.modules.pricing.dto.response.DiscountConfigResponse;
import com.smashflow.backend.modules.pricing.model.enums.DiscountStatus;

class ChatbotCatalogServiceTest {
    @Test void filtersInactiveServicesAndNeverClaimsInventory() {
        var catalog = mock(ServiceCatalogService.class);
        when(catalog.list()).thenReturn(List.of(
            new ServiceResponse(1L, "Nước", Category.DRINK, BigDecimal.TEN, ServiceStatus.ACTIVE),
            new ServiceResponse(2L, "Vợt", Category.RACKET_RENTAL, BigDecimal.TEN, ServiceStatus.OUT_OF_STOCK)));
        var service = new ChatbotCatalogService(catalog, mock(DiscountConfigService.class));
        var items = (List<?>) service.services().get("services");
        assertThat(items).hasSize(1);
        assertThat(((Map<?,?>)items.getFirst()).get("stockStatus")).isEqualTo("UNKNOWN");
    }
    @Test void returnsOnlyActiveDiscountsAndDispatcherRejectsUnknownFunctions() {
        var discounts = mock(DiscountConfigService.class);
        when(discounts.getAllConfigs()).thenReturn(List.of(
            new DiscountConfigResponse(1L, 3, BigDecimal.TEN, DiscountStatus.ACTIVE),
            new DiscountConfigResponse(2L, 6, BigDecimal.TEN, DiscountStatus.INACTIVE)));
        var service = new ChatbotCatalogService(mock(ServiceCatalogService.class), discounts);
        assertThat((List<?>)service.discounts().get("discounts")).hasSize(1);
        var dispatcher = new ChatbotToolDispatcher(mock(ChatbotToolService.class), service);
        assertThatThrownBy(() -> dispatcher.dispatch(new com.smashflow.backend.modules.chatbot.ai.dto.ChatModelToolCall("x", "createBooking", Map.of())))
            .isInstanceOf(IllegalArgumentException.class);
    }
}

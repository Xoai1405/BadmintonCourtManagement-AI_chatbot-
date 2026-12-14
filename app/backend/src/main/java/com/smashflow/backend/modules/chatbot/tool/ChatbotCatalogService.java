package com.smashflow.backend.modules.chatbot.tool;
import java.util.*;
import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;
import com.smashflow.backend.modules.booking.addon.service.ServiceCatalogService;
import com.smashflow.backend.modules.booking.addon.enums.ServiceStatus;
import com.smashflow.backend.modules.pricing.service.DiscountConfigService;
import com.smashflow.backend.modules.pricing.model.enums.DiscountStatus;

@Service
@RequiredArgsConstructor
public class ChatbotCatalogService {
    private final ServiceCatalogService catalog;
    private final DiscountConfigService discounts;
    public Map<String, Object> services() {
        var items = catalog.list().stream().filter(s -> s.status() == ServiceStatus.ACTIVE)
            .map(s -> Map.<String,Object>of("id", s.serviceId(), "name", s.name(), "category", s.category().name(),
                "unitPrice", s.unitPrice(), "status", s.status().name(), "stockStatus", "UNKNOWN")).toList();
        return Map.of("success", true, "services", items, "inventoryMessage", "Chưa có dữ liệu tồn kho. Không thể xác nhận còn hàng.");
    }
    public Map<String, Object> discounts() {
        var items = discounts.getAllConfigs().stream().filter(d -> d.status() == DiscountStatus.ACTIVE)
            .map(d -> Map.<String,Object>of("id", d.id(), "minMonths", d.minMonths(), "discountPercent", d.discountPercent(), "status", d.status().name())).toList();
        return Map.of("success", true, "discounts", items, "message",
            "Đây là chiết khấu gói theo số tháng, không phải mã khuyến mãi. Mức áp dụng và giá cuối lấy từ preview gói.");
    }
}

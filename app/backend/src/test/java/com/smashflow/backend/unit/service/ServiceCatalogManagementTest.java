package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.smashflow.backend.common.exception.ResourceNotFoundException;
import com.smashflow.backend.modules.booking.addon.dto.request.ServiceRequest;
import com.smashflow.backend.modules.booking.addon.dto.response.ServiceResponse;
import com.smashflow.backend.modules.booking.addon.enums.Category;
import com.smashflow.backend.modules.booking.addon.enums.ServiceStatus;
import com.smashflow.backend.modules.booking.addon.model.Service;
import com.smashflow.backend.modules.booking.addon.repository.ServiceRepository;
import com.smashflow.backend.modules.booking.addon.service.ServiceCatalogService;

/** UF26.1 create, UF26.2 update, UF26.3 setStatus, UF26.4 list – ServiceCatalogService. */
class ServiceCatalogManagementTest {

    private final ServiceRepository repo = mock(ServiceRepository.class);
    private final ServiceCatalogService catalog = new ServiceCatalogService(repo);

    private Service water;

    @BeforeEach
    void setUp() {
        water = service(1L, "Nước suối", Category.DRINK, "10000");
        when(repo.findAvailableByIdForUpdate(1L)).thenReturn(Optional.of(water));
        when(repo.findAvailableByIdForUpdate(404L)).thenReturn(Optional.empty());
        when(repo.save(any(Service.class))).thenAnswer(inv -> {
            Service s = inv.getArgument(0);
            if (s.getId() == null) {
                s.setId(5L);
            }
            return s;
        });
    }

    private Service service(Long id, String name, Category category, String price) {
        Service s = new Service();
        s.setId(id);
        s.setName(name);
        s.setCategory(category);
        s.setUnitPrice(new BigDecimal(price));
        s.setStatus(ServiceStatus.ACTIVE);
        return s;
    }

    // ===================== UF26.1 create =====================

    @Test
    @DisplayName("UF26.1-UTCID01: Tạo dịch vụ hợp lệ, tên được trim, trạng thái ACTIVE")
    void create_success() {
        ServiceResponse res = catalog.create(new ServiceRequest("  Nước suối  ", Category.DRINK, new BigDecimal("10000")));

        assertEquals(5L, res.serviceId());
        assertEquals("Nước suối", res.name());
        assertEquals(Category.DRINK, res.category());
        assertEquals(ServiceStatus.ACTIVE, res.status());
    }

    @Test
    @DisplayName("UF26.1-UTCID02: Tên dịch vụ để trống")
    void create_blankName() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> catalog.create(new ServiceRequest("   ", Category.DRINK, new BigDecimal("10000"))));
        assertEquals("Tên dịch vụ phải có từ 1 đến 100 ký tự", ex.getMessage());
        verify(repo, never()).save(any());
    }

    @Test
    @DisplayName("UF26.1-UTCID03: Đơn giá âm")
    void create_negativePrice() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> catalog.create(new ServiceRequest("Nước suối", Category.DRINK, new BigDecimal("-1"))));
        assertEquals("Đơn giá phải không âm và phù hợp DECIMAL(12,2)", ex.getMessage());
        verify(repo, never()).save(any());
    }

    // ===================== UF26.2 update =====================

    @Test
    @DisplayName("UF26.2-UTCID01: Cập nhật tên, danh mục và giá")
    void update_success() {
        ServiceResponse res = catalog.update(1L,
                new ServiceRequest("Vợt cầu lông", Category.RACKET_RENTAL, new BigDecimal("20000")));

        assertEquals("Vợt cầu lông", res.name());
        assertEquals(Category.RACKET_RENTAL, res.category());
        assertEquals(0, new BigDecimal("20000").compareTo(res.unitPrice()));
        verify(repo).save(water);
    }

    @Test
    @DisplayName("UF26.2-UTCID02: Dịch vụ không tồn tại hoặc đã bị ẩn")
    void update_notFound() {
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> catalog.update(404L, new ServiceRequest("Nước", Category.DRINK, new BigDecimal("10000"))));
        assertEquals("Không tìm thấy dịch vụ", ex.getMessage());
        verify(repo, never()).save(any());
    }

    // ===================== UF26.3 setStatus =====================

    @Test
    @DisplayName("UF26.3-UTCID01: Đánh dấu dịch vụ hết hàng")
    void setStatus_outOfStock() {
        ServiceResponse res = catalog.setStatus(1L, ServiceStatus.OUT_OF_STOCK);

        assertEquals(ServiceStatus.OUT_OF_STOCK, res.status());
        assertEquals(ServiceStatus.OUT_OF_STOCK, water.getStatus());
        verify(repo).save(water);
    }

    // ===================== UF26.4 list =====================

    @Test
    @DisplayName("UF26.4-UTCID01: Sắp xếp theo danh mục rồi theo tên không phân biệt hoa thường")
    void list_sortedByCategoryThenName() {
        when(repo.findByDeletedAtIsNullOrderByIdAsc()).thenReturn(List.of(
                service(1L, "Vợt", Category.RACKET_RENTAL, "50000"),
                service(2L, "trà đá", Category.DRINK, "5000"),
                service(3L, "Nước suối", Category.DRINK, "10000")));

        List<ServiceResponse> res = catalog.list();

        assertEquals(List.of("Nước suối", "trà đá", "Vợt"), res.stream().map(ServiceResponse::name).toList());
        verify(repo).findByDeletedAtIsNullOrderByIdAsc();
    }
}

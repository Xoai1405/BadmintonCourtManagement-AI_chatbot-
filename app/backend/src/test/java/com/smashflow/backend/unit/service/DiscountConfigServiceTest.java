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
import org.springframework.data.domain.Sort;

import com.smashflow.backend.modules.booking.recurring.repository.RecurringBookingRepository;
import com.smashflow.backend.modules.pricing.dto.request.DiscountConfigRequest;
import com.smashflow.backend.modules.pricing.dto.response.DiscountConfigResponse;
import com.smashflow.backend.modules.pricing.model.DiscountConfig;
import com.smashflow.backend.modules.pricing.model.enums.DiscountStatus;
import com.smashflow.backend.modules.pricing.repository.DiscountConfigRepository;
import com.smashflow.backend.modules.pricing.service.DiscountConfigService;

/**
 * UF25.1 createConfig, UF25.2 updateConfig, UF25.3 deleteConfig, UF25.4 getAllConfigs
 * – DiscountConfigService.
 */
class DiscountConfigServiceTest {

    private final DiscountConfigRepository discountRepo = mock(DiscountConfigRepository.class);
    private final RecurringBookingRepository recurringRepo = mock(RecurringBookingRepository.class);
    private final DiscountConfigService service = new DiscountConfigService(discountRepo, recurringRepo);

    private DiscountConfig existing;

    @BeforeEach
    void setUp() {
        existing = config(1L, 1, "5");
        when(discountRepo.findById(1L)).thenReturn(Optional.of(existing));
        when(discountRepo.existsById(1L)).thenReturn(true);
        when(discountRepo.findByMinMonths(anyInt())).thenReturn(Optional.empty());
        when(discountRepo.save(any(DiscountConfig.class))).thenAnswer(inv -> {
            DiscountConfig c = inv.getArgument(0);
            if (c.getId() == null) {
                c.setId(10L);
            }
            return c;
        });
    }

    private DiscountConfig config(Long id, int months, String percent) {
        DiscountConfig c = new DiscountConfig();
        c.setId(id);
        c.setMinMonths(months);
        c.setDiscountPercent(new BigDecimal(percent));
        c.setStatus(DiscountStatus.ACTIVE);
        return c;
    }

    // ===================== UF25.1 createConfig =====================

    @Test
    @DisplayName("UF25.1-UTCID01: Tạo mốc chiết khấu 6 tháng mới")
    void createConfig_success() {
        DiscountConfigResponse res = service.createConfig(
                new DiscountConfigRequest(6, new BigDecimal("15"), DiscountStatus.ACTIVE));

        assertEquals(10L, res.id());
        assertEquals(6, res.minMonths());
        assertEquals(0, new BigDecimal("15").compareTo(res.discountPercent()));
        assertEquals(DiscountStatus.ACTIVE, res.status());
        verify(discountRepo).save(any(DiscountConfig.class));
    }

    @Test
    @DisplayName("UF25.1-UTCID02: Mốc tháng đã tồn tại")
    void createConfig_duplicateMonths() {
        when(discountRepo.existsByMinMonths(3)).thenReturn(true);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> service.createConfig(
                new DiscountConfigRequest(3, new BigDecimal("15"), DiscountStatus.ACTIVE)));
        assertEquals("Mốc chiết khấu cho 3 tháng đã tồn tại!", ex.getMessage());
        verify(discountRepo, never()).save(any());
    }

    // ===================== UF25.2 updateConfig =====================

    @Test
    @DisplayName("UF25.2-UTCID01: Cập nhật cấu hình sang mốc 3 tháng, 12%")
    void updateConfig_success() {
        DiscountConfigResponse res = service.updateConfig(1L,
                new DiscountConfigRequest(3, new BigDecimal("12"), DiscountStatus.ACTIVE));

        assertEquals(1L, res.id());
        assertEquals(3, res.minMonths());
        assertEquals(0, new BigDecimal("12").compareTo(res.discountPercent()));
        verify(discountRepo).save(existing);
    }

    @Test
    @DisplayName("UF25.2-UTCID02: Mốc tháng mới đang thuộc cấu hình khác")
    void updateConfig_duplicateMonths() {
        when(discountRepo.findByMinMonths(3)).thenReturn(Optional.of(config(2L, 3, "10")));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> service.updateConfig(1L,
                new DiscountConfigRequest(3, new BigDecimal("12"), DiscountStatus.ACTIVE)));
        assertEquals("Mốc chiết khấu cho 3 tháng đã tồn tại ở cấu hình khác!", ex.getMessage());
        assertEquals(1, existing.getMinMonths());
        verify(discountRepo, never()).save(any());
    }

    // ===================== UF25.3 deleteConfig =====================

    @Test
    @DisplayName("UF25.3-UTCID01: Cấu hình đã được gói lịch cố định sử dụng")
    void deleteConfig_referenced() {
        when(recurringRepo.existsByDiscountConfigId(1L)).thenReturn(true);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> service.deleteConfig(1L));
        assertEquals("Không thể xóa mốc chiết khấu này vì đã có đơn đặt lịch cố định áp dụng!", ex.getMessage());
        verify(discountRepo, never()).deleteById(anyLong());
    }

    @Test
    @DisplayName("UF25.3-UTCID02: Xóa cấu hình chưa được sử dụng")
    void deleteConfig_success() {
        when(recurringRepo.existsByDiscountConfigId(1L)).thenReturn(false);

        service.deleteConfig(1L);

        verify(discountRepo, times(1)).deleteById(1L);
    }

    // ===================== UF25.4 getAllConfigs =====================

    @Test
    @DisplayName("UF25.4-UTCID01: Lấy danh sách sắp xếp tăng dần theo minMonths")
    void getAllConfigs_sortedByMinMonths() {
        when(discountRepo.findAll(any(Sort.class)))
                .thenReturn(List.of(config(1L, 3, "5"), config(2L, 6, "10"), config(3L, 12, "15")));

        List<DiscountConfigResponse> res = service.getAllConfigs();

        assertEquals(List.of(3, 6, 12), res.stream().map(DiscountConfigResponse::minMonths).toList());
        verify(discountRepo).findAll(Sort.by(Sort.Direction.ASC, "minMonths"));
    }
}

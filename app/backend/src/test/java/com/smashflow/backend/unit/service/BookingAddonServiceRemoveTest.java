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
import com.smashflow.backend.modules.booking.addon.dto.response.BookingServiceResponse;
import com.smashflow.backend.modules.booking.addon.enums.ServiceStatus;
import com.smashflow.backend.modules.booking.addon.model.BookingService;
import com.smashflow.backend.modules.booking.addon.model.Service;
import com.smashflow.backend.modules.booking.addon.repository.BookingServiceRepository;
import com.smashflow.backend.modules.booking.addon.repository.ServiceRepository;
import com.smashflow.backend.modules.booking.addon.service.BookingAddonService;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;
import com.smashflow.backend.modules.booking.single.repository.BookingRepository;

/** UF24 – BookingAddonService.remove(Long, Long). */
class BookingAddonServiceRemoveTest {

    private final BookingRepository bookingRepo = mock(BookingRepository.class);
    private final BookingServiceRepository lineRepo = mock(BookingServiceRepository.class);
    private final ServiceRepository serviceRepo = mock(ServiceRepository.class);
    private final BookingAddonService addons = new BookingAddonService(bookingRepo, lineRepo, serviceRepo);

    private Booking booking;
    private BookingService racketLine;
    private BookingService waterLine;

    @BeforeEach
    void setUp() {
        booking = new Booking();
        booking.setId(1L);
        booking.setBookingStatus(BookingStatus.CHECKED_IN);
        booking.setPaymentStatus(PaymentStatus.PAID);
        booking.setCourtPrice(new BigDecimal("120000"));
        booking.setServicePrice(new BigDecimal("35000"));
        booking.setTotalAmount(new BigDecimal("155000"));

        racketLine = line(1L, "Thuê vợt", 2, "10000");
        waterLine = line(3L, "Nước suối", 1, "15000");

        when(bookingRepo.findByIdForUpdate(1L)).thenReturn(Optional.of(booking));
        when(lineRepo.findByBooking_IdAndService_Id(1L, 1L)).thenReturn(Optional.of(racketLine));
        when(lineRepo.findByBooking_IdAndService_Id(1L, 404L)).thenReturn(Optional.empty());
    }

    private BookingService line(Long serviceId, String name, int qty, String price) {
        Service s = new Service();
        s.setId(serviceId);
        s.setName(name);
        s.setUnitPrice(new BigDecimal(price));
        s.setStatus(ServiceStatus.ACTIVE);
        BookingService l = new BookingService();
        l.setBooking(booking);
        l.setService(s);
        l.setServiceNameAtBooking(name);
        l.setPriceAtBooking(new BigDecimal(price));
        l.setQuantity(qty);
        l.setSubtotal(new BigDecimal(price).multiply(BigDecimal.valueOf(qty)));
        return l;
    }

    @Test
    @DisplayName("UF24-UTCID01: Xóa dịch vụ và tính lại tổng tiền từ các dòng còn lại")
    void remove_success() {
        when(lineRepo.findByBooking_IdOrderByIdAsc(1L)).thenReturn(List.of(waterLine));

        List<BookingServiceResponse> lines = addons.remove(1L, 1L);

        verify(lineRepo).delete(racketLine);
        verify(lineRepo).flush();
        assertEquals(0, new BigDecimal("15000").compareTo(booking.getServicePrice()));
        assertEquals(0, new BigDecimal("135000").compareTo(booking.getTotalAmount()));
        assertEquals(1, lines.size());
        assertEquals(3L, lines.get(0).serviceId());
    }

    @Test
    @DisplayName("UF24-UTCID02: Dịch vụ không có trong booking")
    void remove_lineNotFound() {
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class, () -> addons.remove(1L, 404L));
        assertEquals("Dịch vụ không có trong booking", ex.getMessage());
        verify(lineRepo, never()).delete(any(BookingService.class));
        assertEquals(0, new BigDecimal("155000").compareTo(booking.getTotalAmount()));
    }

    @Test
    @DisplayName("UF24-UTCID03: Booking đã kết toán thì không được sửa dịch vụ")
    void remove_settledBooking() {
        booking.setPaymentStatus(PaymentStatus.SETTLED);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> addons.remove(1L, 1L));
        assertEquals("Chỉ sửa dịch vụ khi booking đã check-in, gói còn hoạt động và chưa kết toán", ex.getMessage());
        verify(lineRepo, never()).delete(any(BookingService.class));
    }
}

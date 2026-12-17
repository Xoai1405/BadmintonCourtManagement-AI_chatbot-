
package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.smashflow.backend.modules.booking.addon.dto.request.BookingServiceRequest;
import com.smashflow.backend.modules.booking.addon.enums.ServiceStatus;
import com.smashflow.backend.modules.booking.addon.model.BookingService;
import com.smashflow.backend.modules.booking.addon.repository.BookingServiceRepository;
import com.smashflow.backend.modules.booking.addon.repository.ServiceRepository;
import com.smashflow.backend.modules.booking.addon.service.BookingAddonService;
import com.smashflow.backend.modules.booking.recurring.model.RecurringBooking;
import com.smashflow.backend.modules.booking.recurring.model.enums.RecurBookingStatus;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;
import com.smashflow.backend.modules.booking.single.repository.BookingRepository;
import com.smashflow.backend.common.exception.ResourceNotFoundException;

class BookingAddonServiceTest {

    private final BookingRepository bookingRepo = mock(BookingRepository.class);

    private final BookingServiceRepository lineRepo = mock(BookingServiceRepository.class);

    private final ServiceRepository serviceRepo = mock(ServiceRepository.class);

    private final BookingAddonService addons = new BookingAddonService(bookingRepo, lineRepo, serviceRepo);

    private Booking booking;

    private com.smashflow.backend.modules.booking.addon.model.Service service;

    @BeforeEach
    void setup() {

        booking = new Booking();
        booking.setId(10L);
        booking.setBookingStatus(BookingStatus.CHECKED_IN);
        booking.setPaymentStatus(PaymentStatus.PAID);
        booking.setCourtPrice(new BigDecimal("120000"));
        booking.setServicePrice(BigDecimal.ZERO);
        booking.setTotalAmount(new BigDecimal("120000"));

        service = new com.smashflow.backend.modules.booking.addon.model.Service();
        service.setId(2L);
        service.setName("Thuê vợt");
        service.setUnitPrice(new BigDecimal("10000"));
        service.setStatus(ServiceStatus.ACTIVE);
    }

    // UF07-UTCID01: Thêm dịch vụ mới thành công
    @Test
    void addSnapshotsNameAndPriceThenRecalculates() {

        when(bookingRepo.findByIdForUpdate(10L))
                .thenReturn(Optional.of(booking));

        when(serviceRepo.findAvailableByIdForUpdate(2L))
                .thenReturn(Optional.of(service));

        when(lineRepo.findByBooking_IdAndService_Id(10L, 2L))
                .thenReturn(Optional.empty());

        when(lineRepo.save(any(BookingService.class)))
                .thenAnswer(call -> {
                    BookingService line = call.getArgument(0);

                    when(lineRepo.findByBooking_IdOrderByIdAsc(10L))
                            .thenReturn(List.of(line));

                    return line;
                });

        var lines = addons.add(
                10L,
                new BookingServiceRequest(2L, 2));

        assertEquals(1, lines.size());

        assertEquals("Thuê vợt", lines.get(0).name());
        assertEquals(2, lines.get(0).quantity());

        assertEquals(
                new BigDecimal("10000"),
                lines.get(0).priceAtBooking());

        assertEquals(
                new BigDecimal("20000"),
                lines.get(0).subtotal());

        assertEquals(
                new BigDecimal("20000"),
                booking.getServicePrice());

        assertEquals(
                new BigDecimal("140000"),
                booking.getTotalAmount());

        // Đổi giá catalog sau khi thêm nhưng snapshot không thay đổi
        service.setName("Thuê vợt - Tên mới");
        service.setUnitPrice(new BigDecimal("30000"));

        assertEquals("Thuê vợt", lines.get(0).name());

        assertEquals(
                new BigDecimal("10000"),
                lines.get(0).priceAtBooking());

        verify(lineRepo, times(1)).save(any(BookingService.class));
        verify(bookingRepo, times(1)).save(booking);
    }

    // UF07-UTCID02: Cộng quantity vào line đã tồn tại
    @Test
    void addingExistingLineUsesOriginalPriceAndLimitsQuantity() {

        // Line đã tồn tại với snapshot giá 10.000
        BookingService line = line(2, new BigDecimal("10000"));

        line.setServiceNameAtBooking("Thuê vợt ban đầu");

        // Giá catalog đã thay đổi thành 15.000
        service.setName("Thuê vợt hiện tại");
        service.setUnitPrice(new BigDecimal("15000"));

        when(bookingRepo.findByIdForUpdate(10L))
                .thenReturn(Optional.of(booking));

        when(serviceRepo.findAvailableByIdForUpdate(2L))
                .thenReturn(Optional.of(service));

        when(lineRepo.findByBooking_IdAndService_Id(10L, 2L))
                .thenReturn(Optional.of(line));

        when(lineRepo.findByBooking_IdOrderByIdAsc(10L))
                .thenReturn(List.of(line));

        var lines = addons.add(
                10L,
                new BookingServiceRequest(2L, 3));

        assertEquals(1, lines.size());

        assertEquals(5, line.getQuantity());

        assertEquals(
                new BigDecimal("10000"),
                line.getPriceAtBooking());

        assertEquals(
                new BigDecimal("50000"),
                line.getSubtotal());

        assertEquals(
                new BigDecimal("50000"),
                booking.getServicePrice());

        assertEquals(
                new BigDecimal("170000"),
                booking.getTotalAmount());

        assertEquals("Thuê vợt ban đầu", lines.get(0).name());

        assertEquals(
                new BigDecimal("10000"),
                lines.get(0).priceAtBooking());

        verify(lineRepo, times(1)).save(line);
        verify(bookingRepo, times(1)).save(booking);
    }

    // UF07-UTCID03: Quantity ngoài khoảng 1..99
    @Test
    void rejectsQuantityOutsideRange() {

        // Scenario 1: quantity = 0
        assertThrows(
                IllegalArgumentException.class,
                () -> addons.add(
                        10L,
                        new BookingServiceRequest(2L, 0)));

        // Scenario 2: quantity = 100
        assertThrows(
                IllegalArgumentException.class,
                () -> addons.add(
                        10L,
                        new BookingServiceRequest(2L, 100)));

        // Hai trường hợp trên bị từ chối trước khi truy cập repository
        verifyNoInteractions(bookingRepo, lineRepo, serviceRepo);
    }

    // UF07-UTCID05: Quantity hiện tại 98, thêm 2 sẽ vượt 99 (tách từ UTCID03)
    @Test
    void rejectsQuantityOverTotalLimit() {

        BookingService existingLine = line(98, new BigDecimal("10000"));

        when(bookingRepo.findByIdForUpdate(10L))
                .thenReturn(Optional.of(booking));

        when(serviceRepo.findAvailableByIdForUpdate(2L))
                .thenReturn(Optional.of(service));

        when(lineRepo.findByBooking_IdAndService_Id(10L, 2L))
                .thenReturn(Optional.of(existingLine));

        assertThrows(
                IllegalArgumentException.class,
                () -> addons.add(
                        10L,
                        new BookingServiceRequest(2L, 2)));

        assertEquals(98, existingLine.getQuantity());

        assertEquals(
                new BigDecimal("980000"),
                existingLine.getSubtotal());

        verify(lineRepo, never()).save(any(BookingService.class));
        verify(bookingRepo, never()).save(any(Booking.class));
    }

    // UF07-UTCID04: Booking/package không ở trạng thái được sửa dịch vụ
    @Test
    void rejectsWrongBookingOrPackageState() {

        when(bookingRepo.findByIdForUpdate(10L))
                .thenReturn(Optional.of(booking));

        // Scenario 1: Booking PENDING
        booking.setBookingStatus(BookingStatus.PENDING);

        assertThrows(
                IllegalStateException.class,
                () -> addons.add(10L, new BookingServiceRequest(2L, 1)));

        // Scenario 2: Booking CONFIRMED
        booking.setBookingStatus(BookingStatus.CONFIRMED);

        assertThrows(
                IllegalStateException.class,
                () -> addons.add(10L, new BookingServiceRequest(2L, 1)));

        // Scenario 3: Booking đã SETTLED
        booking.setBookingStatus(BookingStatus.CHECKED_IN);
        booking.setPaymentStatus(PaymentStatus.SETTLED);

        assertThrows(
                IllegalStateException.class,
                () -> addons.add(10L, new BookingServiceRequest(2L, 1)));

        // Scenario 4: Booking thuộc package đã bị hủy
        booking.setPaymentStatus(PaymentStatus.PAID);

        RecurringBooking recurring = new RecurringBooking();
        recurring.setStatus(RecurBookingStatus.CANCELLED);

        booking.setRecurringBooking(recurring);

        assertThrows(
                IllegalStateException.class,
                () -> addons.add(10L, new BookingServiceRequest(2L, 1)));

        verify(lineRepo, never()).save(any(BookingService.class));
        verify(bookingRepo, never()).save(any(Booking.class));
    }

    // UF07-UTCID06: Dịch vụ OUT_OF_STOCK (tách từ UTCID04)
    @Test
    void rejectsOutOfStockService() {

        when(bookingRepo.findByIdForUpdate(10L))
                .thenReturn(Optional.of(booking));

        service.setStatus(ServiceStatus.OUT_OF_STOCK);

        when(serviceRepo.findAvailableByIdForUpdate(2L))
                .thenReturn(Optional.of(service));

        IllegalStateException outOfStock = assertThrows(
                IllegalStateException.class,
                () -> addons.add(10L, new BookingServiceRequest(2L, 1)));

        assertEquals("Dịch vụ hiện không còn hàng", outOfStock.getMessage());

        verify(lineRepo, never()).save(any(BookingService.class));
        verify(bookingRepo, never()).save(any(Booking.class));
    }

    // UF07-UTCID07: Dịch vụ không tồn tại (tách từ UTCID04)
    @Test
    void rejectsMissingService() {

        when(bookingRepo.findByIdForUpdate(10L))
                .thenReturn(Optional.of(booking));

        when(serviceRepo.findAvailableByIdForUpdate(2L))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> addons.add(10L, new BookingServiceRequest(2L, 1)));

        verify(lineRepo, never()).save(any(BookingService.class));
        verify(bookingRepo, never()).save(any(Booking.class));
    }

    // Giữ lại test remove có sẵn, không thuộc 4 UTCID của UF07
    @Test
    void removeRecalculatesAndSettledBookingIsFrozen() {

        BookingService line = line(
                2,
                new BigDecimal("10000"));

        when(bookingRepo.findByIdForUpdate(10L))
                .thenReturn(Optional.of(booking));

        when(lineRepo.findByBooking_IdAndService_Id(10L, 2L))
                .thenReturn(Optional.of(line));

        when(lineRepo.findByBooking_IdOrderByIdAsc(10L))
                .thenReturn(List.of());

        addons.remove(10L, 2L);

        assertEquals(
                BigDecimal.ZERO,
                booking.getServicePrice());

        assertEquals(
                new BigDecimal("120000"),
                booking.getTotalAmount());

        verify(lineRepo).delete(line);

        // Booking SETTLED không được phép sửa dịch vụ
        booking.setPaymentStatus(PaymentStatus.SETTLED);

        assertThrows(
                IllegalStateException.class,
                () -> addons.remove(10L, 2L));

        verify(lineRepo, times(1)).delete(line);
    }

    private BookingService line(int quantity, BigDecimal price) {

        BookingService line = new BookingService();

        line.setBooking(booking);
        line.setService(service);
        line.setServiceNameAtBooking(service.getName());
        line.setPriceAtBooking(price);
        line.setQuantity(quantity);

        line.setSubtotal(
                price.multiply(BigDecimal.valueOf(quantity)));

        return line;
    }
}

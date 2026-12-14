package com.smashflow.backend.unit.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.smashflow.backend.common.config.SecurityConfig;
import com.smashflow.backend.modules.booking.single.controller.BookingController;
import com.smashflow.backend.modules.booking.single.dto.request.CreateBookingRequest;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.model.enums.BookingStatus;
import com.smashflow.backend.modules.booking.single.model.enums.PaymentStatus;
import com.smashflow.backend.modules.booking.single.service.BookingService;
import com.smashflow.backend.modules.court.controller.CourtController;
import com.smashflow.backend.modules.court.dto.response.CourtAvailabilityResponse;
import com.smashflow.backend.modules.court.dto.response.CourtResponse;
import com.smashflow.backend.modules.court.model.Court;
import com.smashflow.backend.modules.court.model.enums.CourtStatus;
import com.smashflow.backend.modules.court.model.enums.CourtType;
import com.smashflow.backend.modules.court.service.CourtService;
import com.smashflow.backend.modules.identity.auth.service.JwtService;
import com.smashflow.backend.modules.identity.security.userdetails.CustomUserDetails;
import com.smashflow.backend.modules.identity.user.model.enums.Role;
import com.smashflow.backend.modules.identity.user.model.enums.UserStatus;

import com.smashflow.backend.modules.booking.recurring.controller.RecurringBookingController;
import com.smashflow.backend.modules.booking.recurring.service.RecurringBookingService;
import com.smashflow.backend.modules.booking.recurring.service.RecurringBookingManagementService;

@WebMvcTest({CourtController.class, BookingController.class, RecurringBookingController.class})
@Import(SecurityConfig.class)
class GuestCourtAndBookingSecurityTest {

    @Autowired MockMvc mvc;
    @MockitoBean RecurringBookingService recurring;
    @MockitoBean RecurringBookingManagementService management;

    @Test void guestCanOnlyPreviewRecurring() throws Exception {
        String path = "/api/recurring-bookings";
        String body = """
                {"courtId":2,"startTime":"17:00","endTime":"18:00","daysOfWeek":["WED"],
                 "startDate":"2099-01-01","endDate":"2099-02-01"}
                """;
        mvc.perform(post(path + "/preview").contentType(MediaType.APPLICATION_JSON).content(body))
            .andExpect(status().isOk());
        mvc.perform(post(path + "/preview").contentType(MediaType.APPLICATION_JSON)
                .content(body.replace("2099-02-01", "2102-02-01"))).andExpect(status().isBadRequest());
        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isUnauthorized());
        mvc.perform(get(path + "/me")).andExpect(status().isUnauthorized());
        mvc.perform(post(path + "/preview").with(user("staff").roles("STAFF"))).andExpect(status().isForbidden());
    }
    @MockitoBean CourtService courtService;
    @MockitoBean BookingService bookingService;
    @MockitoBean JwtService jwtService;
    @MockitoBean UserDetailsService userDetailsService;

    private static final String BOOKING_BODY = """
            {
              "courtId": 1,
              "bookingDate": "2026-12-10",
              "startTime": "18:00",
              "endTime": "19:00"
            }
            """;

    @Test
    void guestCanReadCourtListDetailsAndAvailability() throws Exception {
        CourtResponse court = new CourtResponse(
                1L, "Sân VIP 01", CourtType.VIP_INDOOR, null, "Sân đẹp",
                CourtStatus.ACTIVE, BigDecimal.valueOf(120_000), BigDecimal.valueOf(160_000));
        LocalDate date = LocalDate.of(2026, 12, 10);

        when(courtService.getAllCourts()).thenReturn(List.of(court));
        when(courtService.getCourt(1L)).thenReturn(court);
        when(courtService.getAvailability(1L, date))
                .thenReturn(new CourtAvailabilityResponse(1L, date, List.of()));

        mvc.perform(get("/api/v1/courts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Sân VIP 01"));

        mvc.perform(get("/api/v1/courts/id").param("id", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));

        mvc.perform(get("/api/v1/courts/1/availability").param("date", "2026-12-10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courtId").value(1));
    }

    @Test
    void guestCannotCreateCourtOrBooking() throws Exception {
        mvc.perform(post("/api/v1/courts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/v1/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BOOKING_BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void staffCannotCreateCustomerSelfBooking() throws Exception {
        mvc.perform(post("/api/v1/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BOOKING_BODY))
                .andExpect(status().isForbidden());
    }

    @Test
    void authenticatedCustomerCanCreateBooking() throws Exception {
        CustomUserDetails customer = new CustomUserDetails(
                7L, "Khách A", null, "0901234567", "khach@example.com", "hashed",
                Role.CUSTOMER, UserStatus.ACTIVE, LocalDateTime.now(), null);

        Court court = new Court();
        court.setId(1L);
        court.setName("Sân VIP 01");
        court.setCourtType(CourtType.VIP_INDOOR);

        Booking saved = new Booking();
        saved.setId(99L);
        saved.setBookingCode("BK-0099");
        saved.setCourt(court);
        saved.setBookingDate(LocalDate.of(2026, 12, 10));
        saved.setStartTime(LocalTime.of(18, 0));
        saved.setEndTime(LocalTime.of(19, 0));
        saved.setCourtPrice(BigDecimal.valueOf(160_000));
        saved.setTotalAmount(BigDecimal.valueOf(160_000));
        saved.setBookingStatus(BookingStatus.PENDING);
        saved.setPaymentStatus(PaymentStatus.UNPAID);
        saved.setExpireAt(LocalDateTime.of(2026, 12, 10, 17, 10));

        when(bookingService.createBooking(any(CreateBookingRequest.class), eq(7L)))
                .thenReturn(saved);

        mvc.perform(post("/api/v1/bookings")
                        .with(user(customer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BOOKING_BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.bookingCode").value("BK-0099"));
    }
}

package com.smashflow.backend.unit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.smashflow.backend.modules.booking.recurring.model.RecurringBooking;
import com.smashflow.backend.modules.booking.recurring.repository.RecurringBookingRepository;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.booking.single.repository.BookingRepository;
import com.smashflow.backend.modules.identity.staff.dto.request.CreateStaffRequest;
import com.smashflow.backend.modules.identity.staff.dto.request.UpdateStaffRequest;
import com.smashflow.backend.modules.identity.staff.dto.response.StaffResponse;
import com.smashflow.backend.modules.identity.staff.service.StaffManagementService;
import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.modules.identity.user.model.enums.Role;
import com.smashflow.backend.modules.identity.user.model.enums.UserStatus;
import com.smashflow.backend.modules.identity.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class StaffManagementServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private RecurringBookingRepository recurringBookingRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private StaffManagementService staffManagementService;

    @Test
    void createStaffEncodesProvidedPasswordInsteadOfDefault() {
        when(userRepository.existsByEmail("nv1@smashflow.vn")).thenReturn(false);
        when(userRepository.existsByPhoneNumber("0909123456")).thenReturn(false);
        when(passwordEncoder.encode("MatKhauRieng@2026")).thenReturn("hashed-custom-password");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(5L);
            return saved;
        });

        StaffResponse response = staffManagementService.createStaff(new CreateStaffRequest(
                "  Nhân Viên 1  ",
                " 0909123456 ",
                " NV1@SmashFlow.vn ",
                "MatKhauRieng@2026"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        verify(passwordEncoder).encode("MatKhauRieng@2026");
        verify(passwordEncoder, never()).encode("Staff@123");

        User savedStaff = captor.getValue();
        assertThat(savedStaff.getPassword()).isEqualTo("hashed-custom-password");
        assertThat(savedStaff.getRole()).isEqualTo(Role.STAFF);
        assertThat(savedStaff.getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(savedStaff.isEmailVerified()).isTrue();
        assertThat(response.fullName()).isEqualTo("Nhân Viên 1");
        assertThat(response.email()).isEqualTo("nv1@smashflow.vn");
    }

    @Test
    void updateStaffReflectsUpdatedInformationOnPastBookings() {
        User staff = new User();
        staff.setId(7L);
        staff.setFullName("Nhân viên cũ");
        staff.setPhoneNumber("0909111111");
        staff.setEmail("cu@smashflow.vn");
        staff.setRole(Role.STAFF);
        staff.setStatus(UserStatus.ACTIVE);

        Booking pastSingleBooking = new Booking();
        pastSingleBooking.setId(101L);
        pastSingleBooking.setCreatedByStaff(staff);
        pastSingleBooking.setPaidByStaff(staff);

        RecurringBooking pastRecurringBooking = new RecurringBooking();
        pastRecurringBooking.setId(202L);
        pastRecurringBooking.setCreatedByStaff(staff);

        when(userRepository.findById(7L)).thenReturn(Optional.of(staff));
        when(userRepository.findByEmail("moi@smashflow.vn")).thenReturn(Optional.empty());
        when(userRepository.findByPhoneNumber("0909222222")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        StaffResponse response = staffManagementService.updateStaff(
                7L,
                new UpdateStaffRequest("Nhân viên mới", "0909222222", "Moi@SmashFlow.vn"));

        assertThat(response.fullName()).isEqualTo("Nhân viên mới");
        assertThat(response.phone()).isEqualTo("0909222222");
        assertThat(response.email()).isEqualTo("moi@smashflow.vn");

        assertThat(pastSingleBooking.getCreatedByStaff().getFullName()).isEqualTo("Nhân viên mới");
        assertThat(pastSingleBooking.getPaidByStaff().getFullName()).isEqualTo("Nhân viên mới");
        assertThat(pastRecurringBooking.getCreatedByStaff().getFullName()).isEqualTo("Nhân viên mới");
    }
}

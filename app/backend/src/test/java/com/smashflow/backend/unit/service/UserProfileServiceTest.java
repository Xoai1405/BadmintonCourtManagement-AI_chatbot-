package com.smashflow.backend.unit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.identity.auth.service.JwtService;
import com.smashflow.backend.modules.identity.profile.dto.request.UpdateProfileRequest;
import com.smashflow.backend.modules.identity.profile.dto.response.ProfileResponse;
import com.smashflow.backend.modules.identity.profile.service.UserProfileService;
import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.modules.identity.user.model.enums.Role;
import com.smashflow.backend.modules.identity.user.model.enums.UserStatus;
import com.smashflow.backend.modules.identity.user.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class UserProfileServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private UserProfileService userProfileService;

    @Test
    void updateProfilePersistsChangesAndReflectsOnLinkedBookings() {
        User customer = new User();
        customer.setId(10L);
        customer.setFullName("Nguyen Van C");
        customer.setPhoneNumber("0123456789");
        customer.setEmail("old@gmail.com");
        customer.setRole(Role.CUSTOMER);
        customer.setStatus(UserStatus.ACTIVE);

        Booking existingBooking = new Booking();
        existingBooking.setId(99L);
        existingBooking.setCustomer(customer);

        when(userRepository.findById(10L)).thenReturn(Optional.of(customer));
        when(userRepository.findByEmailIgnoreCase("new@gmail.com")).thenReturn(Optional.empty());
        when(userRepository.findByPhoneNumber("0987654321")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.generateToken(customer)).thenReturn("new-jwt-token");

        UpdateProfileRequest request = new UpdateProfileRequest(
                "  Nguyễn Văn Mới  ",
                " 0987654321 ",
                "  New@Gmail.com ");

        ProfileResponse response = userProfileService.updateProfile(10L, request);

        assertThat(response.fullName()).isEqualTo("Nguyễn Văn Mới");
        assertThat(response.phoneNumber()).isEqualTo("0987654321");
        assertThat(response.email()).isEqualTo("new@gmail.com");
        assertThat(response.token()).isEqualTo("new-jwt-token");

        assertThat(existingBooking.getCustomer().getFullName()).isEqualTo("Nguyễn Văn Mới");
        assertThat(existingBooking.getCustomer().getPhoneNumber()).isEqualTo("0987654321");
        assertThat(existingBooking.getCustomer().getEmail()).isEqualTo("new@gmail.com");
        verify(userRepository).save(customer);
    }

    @Test
    void updateProfileAllowsKeepingOwnEmailAndPhone() {
        User customer = new User();
        customer.setId(10L);
        customer.setFullName("Nguyen Van C");
        customer.setPhoneNumber("0123456789");
        customer.setEmail("test2@gmail.com");
        customer.setRole(Role.CUSTOMER);

        when(userRepository.findById(10L)).thenReturn(Optional.of(customer));
        when(userRepository.findByEmailIgnoreCase("test2@gmail.com")).thenReturn(Optional.of(customer));
        when(userRepository.findByPhoneNumber("0123456789")).thenReturn(Optional.of(customer));
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.generateToken(customer)).thenReturn("same-user-jwt");

        ProfileResponse response = userProfileService.updateProfile(
                10L,
                new UpdateProfileRequest("Nguyen Van C Updated", "0123456789", "test2@gmail.com"));

        assertThat(response.fullName()).isEqualTo("Nguyen Van C Updated");
        verify(userRepository).save(customer);
    }

    @Test
    void updateProfileRejectsDuplicateEmailFromAnotherUser() {
        User customer = new User();
        customer.setId(10L);

        User other = new User();
        other.setId(20L);
        other.setEmail("taken@gmail.com");

        when(userRepository.findById(10L)).thenReturn(Optional.of(customer));
        when(userRepository.findByEmailIgnoreCase("taken@gmail.com")).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> userProfileService.updateProfile(
                10L,
                new UpdateProfileRequest("Nguyen Van C", "0123456789", "taken@gmail.com")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Email");

        verify(userRepository, never()).save(any());
    }

    @Test
    void updateProfileRejectsDuplicatePhoneFromAnotherUser() {
        User customer = new User();
        customer.setId(10L);

        User other = new User();
        other.setId(20L);
        other.setPhoneNumber("0909111222");

        when(userRepository.findById(10L)).thenReturn(Optional.of(customer));
        when(userRepository.findByEmailIgnoreCase("ok@gmail.com")).thenReturn(Optional.empty());
        when(userRepository.findByPhoneNumber("0909111222")).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> userProfileService.updateProfile(
                10L,
                new UpdateProfileRequest("Nguyen Van C", "0909111222", "ok@gmail.com")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Số điện thoại");

        verify(userRepository, never()).save(any());
    }
}

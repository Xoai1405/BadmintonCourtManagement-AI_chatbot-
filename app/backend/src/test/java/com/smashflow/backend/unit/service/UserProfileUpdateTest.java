package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.smashflow.backend.common.exception.ResourceNotFoundException;
import com.smashflow.backend.modules.booking.single.model.Booking;
import com.smashflow.backend.modules.identity.auth.service.JwtService;
import com.smashflow.backend.modules.identity.profile.dto.request.UpdateProfileRequest;
import com.smashflow.backend.modules.identity.profile.dto.response.ProfileResponse;
import com.smashflow.backend.modules.identity.profile.service.UserProfileService;
import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.modules.identity.user.model.enums.Role;
import com.smashflow.backend.modules.identity.user.model.enums.UserStatus;
import com.smashflow.backend.modules.identity.user.repository.UserRepository;

/** UF33.1 updateProfile, UF33.2 getProfile – UserProfileService. */
class UserProfileUpdateTest {

    private final UserRepository userRepo = mock(UserRepository.class);
    private final JwtService jwtService = mock(JwtService.class);
    private final UserProfileService service = new UserProfileService(userRepo, jwtService);

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(7L);
        user.setFullName("Nguyễn Văn A");
        user.setEmail("old@example.com");
        user.setPhoneNumber("0987654321");
        user.setRole(Role.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);

        when(userRepo.findById(7L)).thenReturn(Optional.of(user));
        when(userRepo.findById(404L)).thenReturn(Optional.empty());
        when(userRepo.findByEmailIgnoreCase(anyString())).thenReturn(Optional.empty());
        when(userRepo.findByPhoneNumber(anyString())).thenReturn(Optional.empty());
        when(userRepo.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(jwtService.generateToken(any(User.class))).thenReturn("new-jwt-token");
    }

    private User other() {
        User o = new User();
        o.setId(9L);
        return o;
    }

    // ===================== UF33.1 updateProfile =====================

    @Test
    @DisplayName("UF33.1-UTCID01: Cập nhật hồ sơ, trả token mới, booking liên quan thấy thông tin mới")
    void updateProfile_success() {
        Booking linked = new Booking();
        linked.setId(99L);
        linked.setCustomer(user);

        ProfileResponse res = service.updateProfile(7L,
                new UpdateProfileRequest("Nguyễn Văn An", "0987000111", "New@Example.com"));

        assertEquals("Nguyễn Văn An", res.fullName());
        assertEquals("new@example.com", res.email());
        assertEquals("new-jwt-token", res.token());
        assertEquals("Nguyễn Văn An", linked.getCustomer().getFullName());
        verify(userRepo).save(user);
    }

    @Test
    @DisplayName("UF33.1-UTCID02: Email/số điện thoại trùng với chính tài khoản hiện tại")
    void updateProfile_sameUserContact() {
        when(userRepo.findByEmailIgnoreCase("old@example.com")).thenReturn(Optional.of(user));
        when(userRepo.findByPhoneNumber("0987654321")).thenReturn(Optional.of(user));

        ProfileResponse res = service.updateProfile(7L,
                new UpdateProfileRequest("Nguyễn Văn An", "0987654321", "old@example.com"));

        assertEquals("Nguyễn Văn An", res.fullName());
        verify(userRepo).save(user);
    }

    @Test
    @DisplayName("UF33.1-UTCID03: Email mới thuộc tài khoản khác")
    void updateProfile_duplicateEmail() {
        when(userRepo.findByEmailIgnoreCase("taken@example.com")).thenReturn(Optional.of(other()));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> service.updateProfile(7L,
                new UpdateProfileRequest("Nguyễn Văn A", "0987654321", "taken@example.com")));
        assertEquals("Email này đã được sử dụng", ex.getMessage());
        verify(userRepo, never()).save(any());
    }

    @Test
    @DisplayName("UF33.1-UTCID04: Số điện thoại mới thuộc tài khoản khác")
    void updateProfile_duplicatePhone() {
        when(userRepo.findByPhoneNumber("0911111111")).thenReturn(Optional.of(other()));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> service.updateProfile(7L,
                new UpdateProfileRequest("Nguyễn Văn A", "0911111111", "old@example.com")));
        assertEquals("Số điện thoại này đã được sử dụng", ex.getMessage());
        verify(userRepo, never()).save(any());
    }

    // ===================== UF33.2 getProfile =====================

    @Test
    @DisplayName("UF33.2-UTCID01: Không tìm thấy tài khoản")
    void getProfile_notFound() {
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class, () -> service.getProfile(404L));
        assertEquals("Không tìm thấy tài khoản người dùng", ex.getMessage());
        verifyNoInteractions(jwtService);
    }
}

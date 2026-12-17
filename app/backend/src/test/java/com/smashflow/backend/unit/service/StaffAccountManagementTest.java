package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.smashflow.backend.common.exception.ResourceNotFoundException;
import com.smashflow.backend.modules.booking.recurring.repository.RecurringBookingRepository;
import com.smashflow.backend.modules.booking.single.repository.BookingRepository;
import com.smashflow.backend.modules.identity.staff.dto.request.CreateStaffRequest;
import com.smashflow.backend.modules.identity.staff.dto.request.UpdateStaffRequest;
import com.smashflow.backend.modules.identity.staff.dto.response.StaffResponse;
import com.smashflow.backend.modules.identity.staff.service.StaffManagementService;
import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.modules.identity.user.model.enums.Role;
import com.smashflow.backend.modules.identity.user.model.enums.UserStatus;
import com.smashflow.backend.modules.identity.user.repository.UserRepository;

/** UF32.1 createStaff, UF32.2 updateStaff, UF32.3 updateStaffStatus – StaffManagementService. */
class StaffAccountManagementTest {

    private final UserRepository userRepo = mock(UserRepository.class);
    private final BookingRepository bookingRepo = mock(BookingRepository.class);
    private final RecurringBookingRepository recurringRepo = mock(RecurringBookingRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final StaffManagementService service = new StaffManagementService(userRepo, bookingRepo, recurringRepo,
            passwordEncoder);

    private User staff;

    @BeforeEach
    void setUp() {
        staff = new User();
        staff.setId(1L);
        staff.setFullName("Nguyễn Văn B");
        staff.setEmail("staff@example.com");
        staff.setPhoneNumber("0987654322");
        staff.setRole(Role.STAFF);
        staff.setStatus(UserStatus.ACTIVE);

        when(userRepo.findById(1L)).thenReturn(Optional.of(staff));
        when(userRepo.findById(404L)).thenReturn(Optional.empty());
        when(userRepo.existsByEmail(anyString())).thenReturn(false);
        when(userRepo.existsByPhoneNumber(anyString())).thenReturn(false);
        when(userRepo.findByEmail(anyString())).thenReturn(Optional.empty());
        when(userRepo.findByPhoneNumber(anyString())).thenReturn(Optional.empty());
        when(passwordEncoder.encode("Strong@123")).thenReturn("$2a$encoded");
        when(userRepo.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            if (u.getId() == null) {
                u.setId(20L);
            }
            return u;
        });
    }

    private User otherUser() {
        User other = new User();
        other.setId(9L);
        return other;
    }

    // ===================== UF32.1 createStaff =====================

    @Test
    @DisplayName("UF32.1-UTCID01: Tạo tài khoản nhân viên mới")
    void createStaff_success() {
        StaffResponse res = service.createStaff(
                new CreateStaffRequest("Nguyễn Văn B", "0987654399", "New.Staff@Example.com", "Strong@123"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepo).save(captor.capture());
        User saved = captor.getValue();
        assertEquals(Role.STAFF, saved.getRole());
        assertEquals(UserStatus.ACTIVE, saved.getStatus());
        assertTrue(saved.isEmailVerified());
        assertEquals("$2a$encoded", saved.getPassword());
        assertEquals("new.staff@example.com", res.email());
        assertEquals("ACTIVE", res.status());
    }

    @Test
    @DisplayName("UF32.1-UTCID02: Email đã được sử dụng")
    void createStaff_duplicateEmail() {
        when(userRepo.existsByEmail("staff@example.com")).thenReturn(true);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> service.createStaff(
                new CreateStaffRequest("Nguyễn Văn B", "0987654399", "staff@example.com", "Strong@123")));
        assertEquals("Email này đã được sử dụng!", ex.getMessage());
        verify(userRepo, never()).save(any());
    }

    // ===================== UF32.2 updateStaff =====================

    @Test
    @DisplayName("UF32.2-UTCID01: Cập nhật thông tin nhân viên")
    void updateStaff_success() {
        StaffResponse res = service.updateStaff(1L,
                new UpdateStaffRequest("Nguyễn Văn C", "0987654323", "updated.staff@example.com"));

        assertEquals("Nguyễn Văn C", res.fullName());
        assertEquals("0987654323", res.phone());
        assertEquals("updated.staff@example.com", staff.getEmail());
        verify(userRepo).save(staff);
    }

    @Test
    @DisplayName("UF32.2-UTCID02: Số điện thoại mới thuộc tài khoản khác")
    void updateStaff_duplicatePhone() {
        when(userRepo.findByPhoneNumber("0911111111")).thenReturn(Optional.of(otherUser()));

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> service.updateStaff(1L,
                new UpdateStaffRequest("Nguyễn Văn C", "0911111111", "updated.staff@example.com")));
        assertEquals("Số điện thoại này đã được sử dụng bởi tài khoản khác!", ex.getMessage());
        assertEquals("0987654322", staff.getPhoneNumber());
        verify(userRepo, never()).save(any());
    }

    // ===================== UF32.3 updateStaffStatus =====================

    @Test
    @DisplayName("UF32.3-UTCID01: Khóa tài khoản nhân viên")
    void updateStatus_lock() {
        StaffResponse res = service.updateStaffStatus(1L, "locked");

        assertEquals("LOCKED", res.status());
        assertEquals(UserStatus.LOCKED, staff.getStatus());
    }

    @Test
    @DisplayName("UF32.3-UTCID02: Trạng thái không hợp lệ")
    void updateStatus_invalidValue() {
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> service.updateStaffStatus(1L, "DISABLED"));
        assertEquals("Trạng thái không hợp lệ! Chỉ chấp nhận ACTIVE hoặc LOCKED", ex.getMessage());
        assertEquals(UserStatus.ACTIVE, staff.getStatus());
        verify(userRepo, never()).save(any());
    }

    @Test
    @DisplayName("UF32.3-UTCID03: Không tìm thấy nhân viên")
    void updateStatus_notFound() {
        ResourceNotFoundException ex = assertThrows(ResourceNotFoundException.class,
                () -> service.updateStaffStatus(404L, "LOCKED"));
        assertEquals("Không tìm thấy tài khoản nhân viên với ID: 404", ex.getMessage());
    }
}

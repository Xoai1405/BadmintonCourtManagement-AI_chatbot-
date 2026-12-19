package com.smashflow.backend.unit.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.smashflow.backend.modules.identity.auth.dto.request.LoginRequest;
import com.smashflow.backend.modules.identity.auth.dto.request.RegisterRequest;
import com.smashflow.backend.modules.identity.auth.dto.response.RegisterResponse;
import com.smashflow.backend.modules.identity.auth.exception.EmailNotVerifiedException;
import com.smashflow.backend.modules.identity.auth.service.AuthService;
import com.smashflow.backend.modules.identity.auth.service.EmailVerificationService;
import com.smashflow.backend.modules.identity.auth.service.JwtService;
import com.smashflow.backend.modules.identity.auth.service.LoginResult;
import com.smashflow.backend.modules.identity.auth.service.SessionCreationResult;
import com.smashflow.backend.modules.identity.auth.service.UserSessionService;
import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.modules.identity.user.model.enums.Role;
import com.smashflow.backend.modules.identity.user.model.enums.UserStatus;
import com.smashflow.backend.modules.identity.user.repository.UserRepository;

/** UF16 – AuthService.register(RegisterRequest); UF17 – AuthService.login(LoginRequest). */
class AuthServiceRegisterLoginTest {

    private final UserRepository userRepo = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final JwtService jwtService = mock(JwtService.class);
    private final EmailVerificationService emailVerificationService = mock(EmailVerificationService.class);
    private final UserSessionService userSessionService = mock(UserSessionService.class);

    private final AuthService authService = new AuthService(userRepo, passwordEncoder, jwtService,
            emailVerificationService, userSessionService);

    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(7L);
        user.setFullName("Nguyễn Văn A");
        user.setEmail("user@example.com");
        user.setPhoneNumber("0987654321");
        user.setPassword("$2a$hash");
        user.setRole(Role.CUSTOMER);
        user.setStatus(UserStatus.ACTIVE);
        user.setEmailVerified(true);

        when(userRepo.existsByEmail(anyString())).thenReturn(false);
        when(userRepo.existsByPhoneNumber(anyString())).thenReturn(false);
        when(userRepo.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(100L);
            return u;
        });
        when(passwordEncoder.encode("Abc@1234")).thenReturn("$2a$encoded");

        when(userRepo.findByEmailOrPhoneNumber(anyString(), anyString())).thenReturn(Optional.empty());
        when(userRepo.findByEmailOrPhoneNumber("user@example.com", "user@example.com")).thenReturn(Optional.of(user));
        when(userRepo.findByEmailOrPhoneNumber("0987654321", "0987654321")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Correct@123", "$2a$hash")).thenReturn(true);
        when(jwtService.generateToken(any(User.class))).thenReturn("jwt-token");
        when(userSessionService.createSession(any(User.class))).thenReturn(new SessionCreationResult("raw-refresh"));
    }

    private RegisterRequest registerRequest(String email, String phone) {
        return new RegisterRequest("Nguyễn Văn A", email, phone, "Abc@1234");
    }

    // ===================== UF16 register =====================

    @Test
    @DisplayName("UF16-UTCID01: Đăng ký khách hàng mới thành công")
    void register_success() {
        RegisterResponse res = authService.register(registerRequest("new@example.com", "0987654321"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepo).save(captor.capture());
        User saved = captor.getValue();
        assertEquals(Role.CUSTOMER, saved.getRole());
        assertEquals(UserStatus.ACTIVE, saved.getStatus());
        assertFalse(saved.isEmailVerified());
        verify(emailVerificationService).sendVerificationEmail(saved);
        assertEquals(100L, res.id());
        assertEquals("new@example.com", res.email());
    }

    @Test
    @DisplayName("UF16-UTCID02: Email đã được sử dụng")
    void register_duplicateEmail() {
        when(userRepo.existsByEmail("existing@example.com")).thenReturn(true);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> authService.register(registerRequest("existing@example.com", "0987654321")));
        assertEquals("Email đã được sử dụng", ex.getMessage());
        verify(userRepo, never()).save(any());
        verifyNoInteractions(emailVerificationService);
    }

    @Test
    @DisplayName("UF16-UTCID03: Số điện thoại đã được sử dụng")
    void register_duplicatePhone() {
        when(userRepo.existsByPhoneNumber("0911111111")).thenReturn(true);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> authService.register(registerRequest("new@example.com", "0911111111")));
        assertEquals("Số điện thoại đã được sử dụng", ex.getMessage());
        verify(userRepo, never()).save(any());
        verifyNoInteractions(emailVerificationService);
    }

    @Test
    @DisplayName("UF16-UTCID04: Mật khẩu lưu dạng đã mã hóa, không lưu bản rõ")
    void register_passwordEncoded() {
        authService.register(registerRequest("new@example.com", "0987654321"));

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepo).save(captor.capture());
        assertEquals("$2a$encoded", captor.getValue().getPassword());
        assertNotEquals("Abc@1234", captor.getValue().getPassword());
    }

    // ===================== UF17 login =====================

    @Test
    @DisplayName("UF17-UTCID01: Đăng nhập bằng email")
    void login_byEmail() {
        LoginResult result = authService.login(new LoginRequest("user@example.com", "Correct@123"));

        assertEquals("jwt-token", result.loginResponse().token());
        assertEquals(7L, result.loginResponse().id());
        assertEquals("raw-refresh", result.rawRefreshToken());
        verify(userSessionService, times(1)).createSession(user);
    }

    @Test
    @DisplayName("UF17-UTCID02: Đăng nhập bằng số điện thoại")
    void login_byPhone() {
        LoginResult result = authService.login(new LoginRequest("0987654321", "Correct@123"));

        assertEquals(7L, result.loginResponse().id());
        verify(userRepo).findByEmailOrPhoneNumber("0987654321", "0987654321");
    }

    @Test
    @DisplayName("UF17-UTCID03: Sai mật khẩu")
    void login_wrongPassword() {
        BadCredentialsException ex = assertThrows(BadCredentialsException.class,
                () -> authService.login(new LoginRequest("user@example.com", "Wrong@123")));
        assertEquals("Sai tài khoản hoặc mật khẩu", ex.getMessage());
        verifyNoInteractions(jwtService, userSessionService);
    }

    @Test
    @DisplayName("UF17-UTCID04: Tài khoản bị khóa")
    void login_locked() {
        user.setStatus(UserStatus.LOCKED);

        LockedException ex = assertThrows(LockedException.class,
                () -> authService.login(new LoginRequest("user@example.com", "Correct@123")));
        assertEquals("Tài khoản đã bị khóa", ex.getMessage());
        verifyNoInteractions(jwtService, userSessionService);
    }

    @Test
    @DisplayName("UF17-UTCID05: Email chưa xác thực")
    void login_emailNotVerified() {
        user.setEmailVerified(false);

        assertThrows(EmailNotVerifiedException.class,
                () -> authService.login(new LoginRequest("user@example.com", "Correct@123")));
        verifyNoInteractions(jwtService, userSessionService);
    }

    @Test
    @DisplayName("UF17-UTCID06: Tài khoản không tồn tại")
    void login_userNotFound() {
        BadCredentialsException ex = assertThrows(BadCredentialsException.class,
                () -> authService.login(new LoginRequest("missing@example.com", "Correct@123")));
        assertEquals("Sai tài khoản hoặc mật khẩu", ex.getMessage());
        verifyNoInteractions(jwtService, userSessionService);
    }
}

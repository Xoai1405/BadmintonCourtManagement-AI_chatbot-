package com.smashflow.backend.modules.identity.auth.service;

import java.time.LocalDateTime;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.smashflow.backend.modules.identity.auth.dto.request.LoginRequest;
import com.smashflow.backend.modules.identity.auth.dto.request.RegisterRequest;
import com.smashflow.backend.modules.identity.auth.dto.response.LoginResponse;
import com.smashflow.backend.modules.identity.auth.dto.response.RegisterResponse;
import com.smashflow.backend.modules.identity.auth.exception.EmailNotVerifiedException;
import com.smashflow.backend.modules.identity.auth.exception.InvalidRefreshTokenException;
import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.modules.identity.user.model.enums.Role;
import com.smashflow.backend.modules.identity.user.model.enums.UserStatus;
import com.smashflow.backend.modules.identity.user.repository.UserRepository;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtSer;
    private final EmailVerificationService emailVerificationService;
    private final UserSessionService userSessionService;

    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        if (userRepo.existsByEmail(request.email())) {
            throw new IllegalArgumentException("Email đã được sử dụng");
        }

        if (userRepo.existsByPhoneNumber(request.phoneNumber())) {
            throw new IllegalArgumentException("Số điện thoại đã được sử dụng");
        }

        User user = new User();
        user.setFullName(request.fullName());
        user.setEmail(request.email());
        user.setPhoneNumber(request.phoneNumber());
        user.setRole(Role.CUSTOMER);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setStatus(UserStatus.ACTIVE);
        user.setCreatedAt(LocalDateTime.now());
        user.setEmailVerified(false);

        user = userRepo.save(user);

        emailVerificationService.sendVerificationEmail(user);

        return new RegisterResponse(user.getId(), user.getFullName(), user.getEmail(), user.getPhoneNumber());

    }

    public LoginResult login(LoginRequest request) {
        String id = request.emailOrPhoneNumber();

        User user = userRepo.findByEmailOrPhoneNumber(id, id)
                .filter(u -> passwordEncoder.matches(request.password(), u.getPassword()))
                .orElseThrow(() -> new BadCredentialsException("Sai tài khoản hoặc mật khẩu"));

        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new LockedException("Tài khoản đã bị khóa");
        }
        if (!user.isEmailVerified()) {
            throw new EmailNotVerifiedException(
                    "Email chưa được xác thực. Vui lòng kiểm tra hộp thư của bạn.");
        }

        String accessToken = jwtSer.generateToken(request.emailOrPhoneNumber());

        // Create Session and Refresh Token
        SessionCreationResult sessionResult = userSessionService.createSession(user);

        LoginResponse loginResponse = new LoginResponse(
                accessToken,
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhoneNumber(),
                user.getRole());

        // Return internal result for AuthController
        return new LoginResult(
                loginResponse,
                sessionResult.rawRefreshToken());
    }

    public LoginResult refresh(String rawRefreshToken) {

        // 1. Validate and rotate Refresh Token
        RefreshSessionResult result = userSessionService.refreshSession(rawRefreshToken);

        // 2. Only continue when Rotation succeeds
        if (result.status() != RefreshSessionStatus.ROTATED) {
            throw new InvalidRefreshTokenException(
                    "Refresh session is no longer valid");
        }

        // 3. Validate returned data
        if (result.userId() == null
                || result.rawRefreshToken() == null) {
            throw new InvalidRefreshTokenException(
                    "Invalid refresh session result");
        }

        // 4. Load the latest User information
        User user = userRepo.findById(result.userId())
                .orElseThrow(() -> new InvalidRefreshTokenException(
                        "User no longer exists"));

        // 5. Generate a new Access Token using the canonical identifier
        String accessToken = jwtSer.generateToken(user.getEmail());

        // 6. Build the latest LoginResponse
        LoginResponse loginResponse = new LoginResponse(
                accessToken,
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhoneNumber(),
                user.getRole());

        // 7. Return both results for AuthController
        return new LoginResult(
                loginResponse,
                result.rawRefreshToken());
    }

    public void logout(String rawRefreshToken) {
        userSessionService.revokeSession(rawRefreshToken);
    }

}

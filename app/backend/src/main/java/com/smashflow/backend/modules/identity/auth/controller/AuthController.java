package com.smashflow.backend.modules.identity.auth.controller;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.smashflow.backend.modules.identity.auth.dto.request.ChangePasswordRequest;
import com.smashflow.backend.modules.identity.auth.dto.request.ForgotPasswordRequest;
import com.smashflow.backend.modules.identity.auth.dto.request.LoginRequest;
import com.smashflow.backend.modules.identity.auth.dto.request.RegisterRequest;
import com.smashflow.backend.modules.identity.auth.dto.request.ResendVerificationRequest;
import com.smashflow.backend.modules.identity.auth.dto.request.ResetPasswordRequest;
import com.smashflow.backend.modules.identity.auth.dto.request.VerifyEmailRequest;
import com.smashflow.backend.modules.identity.auth.dto.response.LoginResponse;
import com.smashflow.backend.modules.identity.auth.dto.response.RegisterResponse;
import com.smashflow.backend.modules.identity.auth.service.AuthService;
import com.smashflow.backend.modules.identity.auth.service.EmailService;
import com.smashflow.backend.modules.identity.auth.service.EmailVerificationService;
import com.smashflow.backend.modules.identity.auth.service.PasswordResetService;
import com.smashflow.backend.modules.identity.security.userdetails.CustomUserDetails;
import com.smashflow.backend.modules.identity.auth.service.LoginResult;
import com.smashflow.backend.modules.identity.auth.service.PasswordChangeService;

import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.CookieValue;
import com.smashflow.backend.modules.identity.auth.service.LoginResult;
import org.springframework.beans.factory.annotation.Value;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor

public class AuthController {

        private static final String REFRESH_TOKEN_COOKIE_NAME = "refresh_token";
        private static final String AUTH_COOKIE_PATH = "/api/v1/auth";
        private static final Duration REFRESH_COOKIE_MAX_AGE = Duration.ofDays(7);

        private final AuthService authSer;
        private final EmailService emailService;
        private final PasswordResetService passwordResetService;
        private final PasswordChangeService passwordChangeSer;
        @Value("${app.cors.allowed-origin:http://localhost:5173}")
        private String allowedFrontendOrigin;

        @PostMapping("/register")
        public ResponseEntity<RegisterResponse> register(@Valid @RequestBody RegisterRequest request) {
                RegisterResponse res = authSer.register(request);
                return ResponseEntity.status(HttpStatus.CREATED).body(res);
        }

        @PostMapping("/login")
        public ResponseEntity<LoginResponse> login(
                        @Valid @RequestBody LoginRequest request) {

                LoginResult result = authSer.login(request);

                ResponseCookie refreshCookie = createRefreshTokenCookie(
                                result.rawRefreshToken());

                return ResponseEntity.ok()
                                .header(HttpHeaders.SET_COOKIE, refreshCookie.toString())
                                .body(result.loginResponse());
        }

        private ResponseCookie createRefreshTokenCookie(String rawToken) {
                return ResponseCookie.from(REFRESH_TOKEN_COOKIE_NAME, rawToken)
                                .httpOnly(true)
                                .secure(true)
                                .sameSite("Lax")
                                .path(AUTH_COOKIE_PATH)
                                .maxAge(REFRESH_COOKIE_MAX_AGE)
                                .build();
        }

        @PostMapping("/refresh")
        public ResponseEntity<LoginResponse> refresh(
                        @CookieValue(name = REFRESH_TOKEN_COOKIE_NAME, required = false) String rawRefreshToken,

                        @RequestHeader(value = "Origin", required = false) String origin) {

                validateTrustedOrigin(origin);

                LoginResult result = authSer.refresh(rawRefreshToken);

                ResponseCookie refreshCookie = createRefreshTokenCookie(result.rawRefreshToken());

                return ResponseEntity.ok()
                                .header(HttpHeaders.SET_COOKIE, refreshCookie.toString())
                                .body(result.loginResponse());
        }

        @PostMapping("/logout")
        public ResponseEntity<Void> logout(
                        @CookieValue(name = REFRESH_TOKEN_COOKIE_NAME, required = false) String rawRefreshToken,

                        @RequestHeader(value = "Origin", required = false) String origin) {

                validateTrustedOrigin(origin);

                authSer.logout(rawRefreshToken);

                ResponseCookie clearCookie = clearRefreshTokenCookie();

                return ResponseEntity.noContent()
                                .header(HttpHeaders.SET_COOKIE, clearCookie.toString())
                                .build();
        }

        private void validateTrustedOrigin(String origin) {
                if (origin == null || !allowedFrontendOrigin.equals(origin)) {
                        throw new ResponseStatusException(
                                        HttpStatus.FORBIDDEN,
                                        "Origin không được phép");
                }
        }

        private ResponseCookie clearRefreshTokenCookie() {
                return ResponseCookie.from(REFRESH_TOKEN_COOKIE_NAME, "")
                                .httpOnly(true)
                                .secure(true)
                                .sameSite("Lax")
                                .path(AUTH_COOKIE_PATH)
                                .maxAge(Duration.ZERO)
                                .build();
        }

        private final EmailVerificationService emailVerificationService;

        @PostMapping("/verify-email")
        public ResponseEntity<Map<String, String>> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
                emailVerificationService.verify(request.token());
                return ResponseEntity.ok(Map.of("message", "Xác thực email thành công"));
        }

        @PostMapping("/resend-verification")
        public ResponseEntity<Map<String, String>> resendVerification(
                        @Valid @RequestBody ResendVerificationRequest request) {
                emailVerificationService.resend(request.emailOrPhoneNumber());
                return ResponseEntity.ok(Map.of("message",
                                "Nếu tài khoản tồn tại và chưa xác thực, chúng tôi đã gửi lại link. Vui lòng kiểm tra hộp thư."));
        }

        @PostMapping("/forgot-password")
        public ResponseEntity<Map<String, String>> forgotPassword(
                        @Valid @RequestBody ForgotPasswordRequest request) {
                passwordResetService.requestReset(request.email());
                return ResponseEntity.ok(Map.of("message",
                                "Nếu email tồn tại trong hệ thống, chúng tôi đã gửi link đặt lại mật khẩu. "
                                                + "Link có hiệu lực trong 30 phút."));
        }

        @PostMapping("/change-password")
        public ResponseEntity<Void> changePassword(
                        @AuthenticationPrincipal CustomUserDetails userDetails,
                        @Valid @RequestBody ChangePasswordRequest request) {

                passwordChangeSer.changePassword(
                                userDetails.getUserId(),
                                request);

                return ResponseEntity.noContent()
                                .header(
                                                HttpHeaders.SET_COOKIE,
                                                clearRefreshTokenCookie().toString())
                                .build();
        }

        @PostMapping("/reset-password")
        public ResponseEntity<Map<String, String>> resetPassword(
                        @Valid @RequestBody ResetPasswordRequest request) {
                passwordResetService.resetPassword(request.token(), request.newPassword());
                return ResponseEntity.ok(Map.of("message",
                                "Đặt lại mật khẩu thành công. Vui lòng đăng nhập bằng mật khẩu mới."));
        }
}

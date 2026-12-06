package com.smashflow.backend.modules.identity.auth.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.mail.MailException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smashflow.backend.modules.identity.auth.dto.request.ChangePasswordRequest;
import com.smashflow.backend.modules.identity.auth.dto.request.RegisterRequest;
import com.smashflow.backend.modules.identity.auth.dto.response.RegisterResponse;
import com.smashflow.backend.modules.identity.auth.model.UserSession;
import com.smashflow.backend.modules.identity.auth.repository.UserSessionRepository;
import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.modules.identity.user.repository.UserRepository;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Service
public class PasswordChangeService {
    private static final String SAME_PASSWORD = "Mật khẩu mới phải khác mật khẩu hiện tại";
    private static final Logger log = LoggerFactory.getLogger(PasswordChangeService.class);

    private final UserRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final UserSessionService userSessionSer;

    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = userRepo.findById(userId).orElseThrow(() -> new IllegalArgumentException("Không khớp người dùng "));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new IllegalArgumentException("Mật khẩu hiện tại sai");
        }
        ;

        if (passwordEncoder.matches(request.newPassword(), user.getPassword())) {
            throw new IllegalArgumentException(SAME_PASSWORD);
        }

        user.setPassword(passwordEncoder.encode(request.newPassword()));

        LocalDateTime now = LocalDateTime.now();
        user.setPasswordChangedAt(now.truncatedTo(ChronoUnit.SECONDS));
        userRepo.save(user);

        // thu hồi toàn bộ session cũ
        userSessionSer.revokeAllSessions(user);

        try {
            emailService.send(
                    user.getEmail(),
                    "Mật khẩu SmashFlow của bạn đã được thay đổi",
                    "Chào " + user.getFullName() + ",\n\n"
                            + "Mật khẩu tài khoản SmashFlow của bạn vừa được thay đổi.\n"
                            + "Nếu không phải bạn thực hiện, hãy liên hệ ngay với quản lý sân để được hỗ trợ.");
        } catch (MailException e) {

            log.warn("Không gửi được email thông báo đổi mật khẩu cho user {}", user.getId(), e);
        }

    }
}

package com.smashflow.backend.modules.identity.profile.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smashflow.backend.common.exception.ResourceNotFoundException;
import com.smashflow.backend.modules.identity.auth.service.JwtService;
import com.smashflow.backend.modules.identity.profile.dto.request.UpdateProfileRequest;
import com.smashflow.backend.modules.identity.profile.dto.response.ProfileResponse;
import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.modules.identity.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UserProfileService {

    private final UserRepository userRepository;
    private final JwtService jwtService;

    @Transactional(readOnly = true)
    public ProfileResponse getProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản người dùng"));
        return ProfileResponse.fromUser(user, null);
    }

    @Transactional
    public ProfileResponse updateProfile(Long userId, UpdateProfileRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản người dùng"));

        String fullName = request.fullName().trim();
        String phoneNumber = request.phoneNumber().trim();
        String email = request.email().trim().toLowerCase();

        if (fullName.isEmpty()) {
            throw new IllegalArgumentException("Họ và tên không được để trống");
        }

        userRepository.findByEmailIgnoreCase(email).ifPresent(existing -> {
            if (!existing.getId().equals(userId)) {
                throw new IllegalArgumentException("Email này đã được sử dụng");
            }
        });

        userRepository.findByPhoneNumber(phoneNumber).ifPresent(existing -> {
            if (!existing.getId().equals(userId)) {
                throw new IllegalArgumentException("Số điện thoại này đã được sử dụng");
            }
        });

        user.setFullName(fullName);
        user.setPhoneNumber(phoneNumber);
        user.setEmail(email);

        User saved = userRepository.save(user);
        String newAccessToken = jwtService.generateToken(saved);

        return ProfileResponse.fromUser(saved, newAccessToken);
    }
}

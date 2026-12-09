package com.smashflow.backend.modules.identity.profile.dto.response;

import com.smashflow.backend.modules.identity.user.model.User;
import com.smashflow.backend.modules.identity.user.model.enums.Role;

public record ProfileResponse(
        Long id,
        String fullName,
        String email,
        String phoneNumber,
        Role role,
        String token) {

    public static ProfileResponse fromUser(User user, String token) {
        return new ProfileResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhoneNumber(),
                user.getRole(),
                token);
    }
}

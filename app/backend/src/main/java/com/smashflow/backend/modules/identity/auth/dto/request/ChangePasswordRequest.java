package com.smashflow.backend.modules.identity.auth.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank(message = "Mật khẩu hiện tại không được để trống") String currentPassword,

        @NotBlank(message = "Mẩu khẩu mới không được để trống ") @Size(min = 8, message = "Mật khẩu tối thiểu 8 kí tự.") String newPassword) {

}

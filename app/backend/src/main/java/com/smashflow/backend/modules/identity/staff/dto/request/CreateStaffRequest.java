package com.smashflow.backend.modules.identity.staff.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateStaffRequest(
                @NotBlank(message = "Họ và tên không được để trống") String fullName,

                @NotBlank(message = "Số điện thoại không được để trống") @Pattern(regexp = "^\\+?[\\d\\s().-]{9,16}$", message = "Số điện thoại không hợp lệ") String phone,

                @NotBlank(message = "Email không được để trống") @Email(message = "Email không đúng định dạng") String email,

                @NotBlank(message = "Mật khẩu không được để trống") @Size(min = 8, message = "Mật khẩu phải có ít nhất 8 ký tự") String password) {
}
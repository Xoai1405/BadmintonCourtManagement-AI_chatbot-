package com.smashflow.backend.modules.booking.staff.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record StaffCreateNewCustomerAccountRequest(
        @NotBlank(message = "Tên khách hàng không được để trống") String nameCustomer,

        @NotBlank(message = "Số điện thoại không được để trống") String phoneNumber,

        @NotBlank(message = "Email không được để trống") @Email String email

) {

}

package com.smashflow.backend.modules.faq.dto.request;

import com.smashflow.backend.modules.faq.model.enums.FaqStatus;

import jakarta.validation.constraints.NotNull;

public record FaqStatusUpdateRequest(

        @NotNull(message = "Trạng thái FAQ không được để trống") FaqStatus status

) {
}
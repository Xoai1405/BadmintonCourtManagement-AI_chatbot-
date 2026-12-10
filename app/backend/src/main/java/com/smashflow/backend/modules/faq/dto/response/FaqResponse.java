package com.smashflow.backend.modules.faq.dto.response;

import java.time.LocalDateTime;

import com.smashflow.backend.modules.faq.model.enums.FaqStatus;

public record FaqResponse(

        Long id,

        String question,

        String answer,

        String category,

        String keywords,

        FaqStatus status,

        Long createdBy,

        Long updatedBy,

        LocalDateTime createdAt,

        LocalDateTime updatedAt

) {
}
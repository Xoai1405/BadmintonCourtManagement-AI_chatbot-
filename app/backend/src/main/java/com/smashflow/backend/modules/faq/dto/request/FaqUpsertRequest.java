
package com.smashflow.backend.modules.faq.dto.request;

import com.smashflow.backend.modules.faq.model.enums.FaqCategory;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record FaqUpsertRequest(

        @NotBlank(message = "Câu hỏi không được để trống") @Size(max = 500, message = "Câu hỏi không được vượt quá 500 ký tự") String question,

        @NotBlank(message = "Câu trả lời không được để trống") @Size(max = 2000, message = "Câu trả lời không được vượt quá 2000 ký tự") String answer,

        @NotNull(message = "Vui lòng chọn danh mục FAQ") FaqCategory category,

        @Size(max = 1000, message = "Từ khóa không được vượt quá 1000 ký tự") String keywords

) {
}

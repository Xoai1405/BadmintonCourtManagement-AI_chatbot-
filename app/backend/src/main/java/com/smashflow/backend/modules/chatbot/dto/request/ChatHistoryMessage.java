
package com.smashflow.backend.modules.chatbot.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ChatHistoryMessage(

        @NotBlank(message = "Role không được để trống") @Pattern(regexp = "(?i)^(user|model)$", message = "Role chỉ được phép là user hoặc model") String role,

        @NotBlank(message = "Nội dung tin nhắn không được để trống") @Size(max = 2000, message = "Nội dung không được vượt quá 2000 ký tự") String content

) {
}

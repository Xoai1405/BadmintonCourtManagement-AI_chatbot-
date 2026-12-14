package com.smashflow.backend.modules.chatbot.service;
import java.text.Normalizer;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import com.smashflow.backend.modules.chatbot.dto.SupportHandoff;

@Service
public class ChatbotSupportService {
    private final String email;
    private final String phone;
    public ChatbotSupportService(@Value("${chatbot.support.email:}") String email,
            @Value("${chatbot.support.phone:}") String phone) {
        this.email = email != null && email.matches("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}") ? email : null;
        String cleaned = phone == null ? "" : phone.replaceAll("[ ()-]", "");
        this.phone = cleaned.matches("\\+?[0-9]{8,15}") ? cleaned : null;
    }
    public SupportHandoff get(String reason) {
        return new SupportHandoff(email == null && phone == null ? "UNAVAILABLE" : "AVAILABLE", reason, email, phone);
    }
    public boolean requested(String message) {
        String text = Normalizer.normalize(message, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        return text.matches("(?s).*(gap|noi chuyen|ket noi|lien he|chuyen|goi|ho tro tu)\\s+(voi\\s+)?(nhan vien|staff|nguoi that).*")
            || text.matches("(?s).*(nhan vien|staff)\\s+(ho tro|tu van).*");
    }
}

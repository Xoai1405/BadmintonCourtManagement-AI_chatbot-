
package com.smashflow.backend.modules.faq.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.smashflow.backend.modules.faq.model.Faq;
import com.smashflow.backend.modules.faq.model.enums.FaqStatus;
import com.smashflow.backend.modules.faq.repository.FaqRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FaqKnowledgeService {

    private final FaqRepository faqRepository;

    /**
     * Lấy toàn bộ FAQ đã xuất bản và chuyển thành
     * nội dung kiến thức dành cho Chatbot.
     *
     * Không cache kết quả để Manager có thể cập nhật FAQ
     * và chatbot sử dụng nội dung mới ở request tiếp theo.
     */
    public String getPublishedKnowledge() {

        List<Faq> publishedFaqs = faqRepository.findByStatusOrderByUpdatedAtDesc(
                FaqStatus.PUBLISHED);

        if (publishedFaqs.isEmpty()) {
            return """
                    Hiện tại chưa có FAQ nào được xuất bản.

                    Không được tự suy diễn chính sách hoặc quy trình
                    của SmashFlow khi không có thông tin xác thực.
                    """;
        }

        StringBuilder knowledge = new StringBuilder();

        knowledge.append("# PUBLISHED FAQ KNOWLEDGE\n\n");

        knowledge.append("Tổng số FAQ: ")
                .append(publishedFaqs.size())
                .append("\n\n");

        for (Faq faq : publishedFaqs) {

            knowledge.append("====================================\n");

            knowledge.append("FAQ ID: ")
                    .append(faq.getId())
                    .append("\n");

            knowledge.append("CATEGORY: ")
                    .append(
                            faq.getCategory() == null
                                    ? "GENERAL"
                                    : faq.getCategory())
                    .append("\n");

            knowledge.append("QUESTION:\n")
                    .append(faq.getQuestion())
                    .append("\n\n");

            knowledge.append("ANSWER:\n")
                    .append(faq.getAnswer())
                    .append("\n\n");

            if (faq.getKeywords() != null
                    && !faq.getKeywords().isBlank()) {

                knowledge.append("KEYWORDS:\n")
                        .append(faq.getKeywords())
                        .append("\n\n");
            }
        }

        knowledge.append("====================================\n");

        return knowledge.toString();
    }
}

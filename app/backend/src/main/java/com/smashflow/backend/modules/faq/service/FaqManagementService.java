
package com.smashflow.backend.modules.faq.service;

import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.smashflow.backend.common.exception.ResourceNotFoundException;
import com.smashflow.backend.modules.faq.dto.request.FaqUpsertRequest;
import com.smashflow.backend.modules.faq.dto.response.FaqResponse;
import com.smashflow.backend.modules.faq.model.Faq;
import com.smashflow.backend.modules.faq.model.enums.FaqCategory;
import com.smashflow.backend.modules.faq.model.enums.FaqStatus;
import com.smashflow.backend.modules.faq.repository.FaqRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FaqManagementService {

    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final int MAX_PAGE_SIZE = 100;

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id",
            "question",
            "category",
            "status",
            "createdAt",
            "updatedAt");

    private final FaqRepository faqRepository;

    /**
     * Lấy danh sách FAQ có tìm kiếm, lọc và phân trang.
     */
    public Page<FaqResponse> getFaqs(
            String keyword,
            FaqCategory category,
            FaqStatus status,
            int page,
            int size,
            String sortBy,
            String direction) {

        validatePagination(page, size);

        String safeSortBy = ALLOWED_SORT_FIELDS.contains(sortBy)
                ? sortBy
                : "updatedAt";

        Sort.Direction sortDirection = "ASC".equalsIgnoreCase(direction)
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;

        Pageable pageable = PageRequest.of(
                page,
                size,
                Sort.by(sortDirection, safeSortBy));

        Specification<Faq> specification = (root, query, criteriaBuilder) -> criteriaBuilder.conjunction();

        // Tìm kiếm trong câu hỏi, câu trả lời và từ khóa.
        if (StringUtils.hasText(keyword)) {

            String searchPattern = "%" + keyword.trim().toLowerCase() + "%";

            specification = specification.and(
                    (root, query, cb) -> cb.or(
                            cb.like(
                                    cb.lower(root.get("question")),
                                    searchPattern),
                            cb.like(
                                    cb.lower(root.get("answer")),
                                    searchPattern),
                            cb.like(
                                    cb.lower(root.get("keywords")),
                                    searchPattern)));
        }

        // Lọc theo danh mục.
        if (category != null) {

            specification = specification.and(
                    (root, query, cb) -> cb.equal(
                            root.get("category"),
                            category.name()));
        }

        // Lọc theo trạng thái.
        if (status != null) {

            specification = specification.and(
                    (root, query, cb) -> cb.equal(
                            root.get("status"),
                            status));
        }

        return faqRepository.findAll(specification, pageable)
                .map(this::mapToResponse);
    }

    /**
     * Lấy chi tiết FAQ.
     */
    public FaqResponse getFaqById(Long id) {

        Faq faq = findFaqOrThrow(id);

        return mapToResponse(faq);
    }

    /**
     * Tạo FAQ mới.
     *
     * FAQ mới luôn bắt đầu ở trạng thái DRAFT.
     */
    @Transactional
    public FaqResponse createFaq(
            FaqUpsertRequest request,
            Long managerId) {

        Faq faq = new Faq();

        faq.setQuestion(request.question().trim());
        faq.setAnswer(request.answer().trim());
        faq.setCategory(request.category().name());
        faq.setKeywords(normalizeKeywords(request.keywords()));

        faq.setStatus(FaqStatus.DRAFT);

        faq.setCreatedBy(managerId);
        faq.setUpdatedBy(managerId);

        Faq savedFaq = faqRepository.save(faq);

        return mapToResponse(savedFaq);
    }

    /**
     * Cập nhật nội dung FAQ.
     *
     * Việc chỉnh sửa nội dung không tự động thay đổi trạng thái.
     */
    @Transactional
    public FaqResponse updateFaq(
            Long id,
            FaqUpsertRequest request,
            Long managerId) {

        Faq faq = findFaqOrThrow(id);

        faq.setQuestion(request.question().trim());
        faq.setAnswer(request.answer().trim());
        faq.setCategory(request.category().name());
        faq.setKeywords(normalizeKeywords(request.keywords()));

        faq.setUpdatedBy(managerId);

        Faq updatedFaq = faqRepository.save(faq);

        return mapToResponse(updatedFaq);
    }

    /**
     * Thay đổi trạng thái FAQ.
     *
     * DRAFT -> PUBLISHED
     * PUBLISHED -> DRAFT / ARCHIVED
     * ARCHIVED -> DRAFT / PUBLISHED
     */
    @Transactional
    public FaqResponse updateFaqStatus(
            Long id,
            FaqStatus newStatus,
            Long managerId) {

        Faq faq = findFaqOrThrow(id);

        faq.setStatus(newStatus);
        faq.setUpdatedBy(managerId);

        Faq updatedFaq = faqRepository.save(faq);

        return mapToResponse(updatedFaq);
    }

    /**
     * Xóa FAQ khỏi Database.
     *
     * Đây là xóa vật lý, khác với ARCHIVED.
     */
    @Transactional
    public void deleteFaq(Long id) {

        Faq faq = findFaqOrThrow(id);

        faqRepository.delete(faq);
    }

    /**
     * Lấy thống kê số lượng FAQ theo trạng thái.
     */
    public FaqStatistics getStatistics() {

        return new FaqStatistics(
                faqRepository.countByStatus(FaqStatus.DRAFT),
                faqRepository.countByStatus(FaqStatus.PUBLISHED),
                faqRepository.countByStatus(FaqStatus.ARCHIVED),
                faqRepository.count());
    }

    private Faq findFaqOrThrow(Long id) {

        return faqRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy FAQ với ID: " + id));
    }

    private String normalizeKeywords(String keywords) {

        return keywords == null
                ? ""
                : keywords.trim();
    }

    private void validatePagination(int page, int size) {

        if (page < 0) {
            throw new IllegalArgumentException(
                    "Số trang không được nhỏ hơn 0");
        }

        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new IllegalArgumentException(
                    "Kích thước trang phải từ 1 đến " + MAX_PAGE_SIZE);
        }
    }

    private FaqResponse mapToResponse(Faq faq) {

        return new FaqResponse(
                faq.getId(),
                faq.getQuestion(),
                faq.getAnswer(),
                faq.getCategory(),
                faq.getKeywords(),
                faq.getStatus(),
                faq.getCreatedBy(),
                faq.getUpdatedBy(),
                faq.getCreatedAt(),
                faq.getUpdatedAt());
    }

    public record FaqStatistics(
            long draft,
            long published,
            long archived,
            long total) {
    }
}


package com.smashflow.backend.modules.faq.controller;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import com.smashflow.backend.modules.faq.dto.request.FaqStatusUpdateRequest;
import com.smashflow.backend.modules.faq.dto.request.FaqUpsertRequest;
import com.smashflow.backend.modules.faq.dto.response.FaqResponse;
import com.smashflow.backend.modules.faq.model.enums.FaqCategory;
import com.smashflow.backend.modules.faq.model.enums.FaqStatus;
import com.smashflow.backend.modules.faq.service.FaqManagementService;
import com.smashflow.backend.modules.identity.security.userdetails.CustomUserDetails;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/admin/faqs")
@RequiredArgsConstructor
public class FaqManagementController {

    private final FaqManagementService faqManagementService;

    /**
     * GET /api/v1/admin/faqs
     *
     * Lấy danh sách FAQ, hỗ trợ:
     * - keyword
     * - category
     * - status
     * - phân trang
     * - sắp xếp
     */
    @GetMapping
    public ResponseEntity<Page<FaqResponse>> getFaqs(

            @RequestParam(required = false) String keyword,

            @RequestParam(required = false) FaqCategory category,

            @RequestParam(required = false) FaqStatus status,

            @RequestParam(defaultValue = "0") int page,

            @RequestParam(defaultValue = "10") int size,

            @RequestParam(defaultValue = "updatedAt") String sortBy,

            @RequestParam(defaultValue = "DESC") String direction

    ) {

        return ResponseEntity.ok(
                faqManagementService.getFaqs(
                        keyword,
                        category,
                        status,
                        page,
                        size,
                        sortBy,
                        direction));
    }

    /**
     * GET /api/v1/admin/faqs/statistics
     *
     * Thống kê FAQ theo trạng thái.
     */
    @GetMapping("/statistics")
    public ResponseEntity<FaqManagementService.FaqStatistics> getStatistics() {

        return ResponseEntity.ok(
                faqManagementService.getStatistics());
    }

    /**
     * GET /api/v1/admin/faqs/{id}
     *
     * Lấy chi tiết một FAQ.
     */
    @GetMapping("/{id}")
    public ResponseEntity<FaqResponse> getFaqById(
            @PathVariable Long id) {

        return ResponseEntity.ok(
                faqManagementService.getFaqById(id));
    }

    /**
     * POST /api/v1/admin/faqs
     *
     * Tạo FAQ mới.
     * Người tạo được lấy từ JWT, không nhận từ request body.
     */
    @PostMapping
    public ResponseEntity<FaqResponse> createFaq(

            @Valid @RequestBody FaqUpsertRequest request,

            @AuthenticationPrincipal CustomUserDetails currentUser

    ) {

        FaqResponse response = faqManagementService.createFaq(
                request,
                currentUser.getUserId());

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    /**
     * PUT /api/v1/admin/faqs/{id}
     *
     * Cập nhật nội dung FAQ.
     */
    @PutMapping("/{id}")
    public ResponseEntity<FaqResponse> updateFaq(

            @PathVariable Long id,

            @Valid @RequestBody FaqUpsertRequest request,

            @AuthenticationPrincipal CustomUserDetails currentUser

    ) {

        return ResponseEntity.ok(
                faqManagementService.updateFaq(
                        id,
                        request,
                        currentUser.getUserId()));
    }

    /**
     * PATCH /api/v1/admin/faqs/{id}/status
     *
     * Thay đổi trạng thái xuất bản.
     */
    @PatchMapping("/{id}/status")
    public ResponseEntity<FaqResponse> updateFaqStatus(

            @PathVariable Long id,

            @Valid @RequestBody FaqStatusUpdateRequest request,

            @AuthenticationPrincipal CustomUserDetails currentUser

    ) {

        return ResponseEntity.ok(
                faqManagementService.updateFaqStatus(
                        id,
                        request.status(),
                        currentUser.getUserId()));
    }

    /**
     * DELETE /api/v1/admin/faqs/{id}
     *
     * Xóa FAQ khỏi Database.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteFaq(
            @PathVariable Long id) {

        faqManagementService.deleteFaq(id);

        return ResponseEntity.noContent().build();
    }
}

package com.smashflow.backend.modules.faq.model.enums;

/**
 * Trạng thái xuất bản của FAQ.
 */
public enum FaqStatus {

    DRAFT,

    PUBLISHED,
    /**
     * Đã lưu trữ.
     * AI không được phép sử dụng.
     */
    ARCHIVED
}
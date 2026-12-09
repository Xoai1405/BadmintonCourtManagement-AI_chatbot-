
-- =====================================================
-- V16: Extend FAQs for Manager Knowledge Management
-- =====================================================

-- Các từ khóa liên quan đến FAQ.
ALTER TABLE faqs
ADD COLUMN keywords TEXT NOT NULL DEFAULT '';

-- Trạng thái xuất bản FAQ.
-- Dữ liệu cũ được mặc định là PUBLISHED để không làm
-- mất khả năng sử dụng những FAQ đã tồn tại.
ALTER TABLE faqs
ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'PUBLISHED';

-- Người tạo FAQ.
ALTER TABLE faqs
ADD COLUMN created_by BIGINT NULL;

ALTER TABLE faqs
ADD CONSTRAINT fk_faq_created_by
FOREIGN KEY (created_by)
REFERENCES users(id)
ON DELETE SET NULL;

-- Ngày tạo FAQ.
ALTER TABLE faqs
ADD COLUMN created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;

-- FAQ mới tạo mặc định là bản nháp.
ALTER TABLE faqs
ALTER COLUMN status SET DEFAULT 'DRAFT';

-- Ràng buộc trạng thái.
ALTER TABLE faqs
ADD CONSTRAINT chk_faq_status
CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED'));

-- Index phục vụ lọc FAQ theo trạng thái và danh mục.
CREATE INDEX idx_faqs_status_category
ON faqs(status, category);

-- Index phục vụ sắp xếp FAQ mới cập nhật.
CREATE INDEX idx_faqs_updated_at
ON faqs(updated_at DESC);

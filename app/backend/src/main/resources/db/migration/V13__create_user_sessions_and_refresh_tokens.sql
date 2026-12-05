-- Quản lý các phiên đăng nhập của người dùng.
-- Mỗi lần đăng nhập thành công tạo một Session mới.
CREATE TABLE user_sessions (
    id                  BIGSERIAL PRIMARY KEY,
    user_id             BIGINT      NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status              VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at          TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    idle_expires_at     TIMESTAMP   NOT NULL,
    absolute_expires_at TIMESTAMP   NOT NULL,
    revoked_at          TIMESTAMP   NULL,

    CONSTRAINT chk_user_sessions_status
        CHECK (status IN ('ACTIVE', 'REVOKED', 'EXPIRED')),
    CONSTRAINT chk_user_sessions_idle_expires_after_created
        CHECK (idle_expires_at > created_at),
    CONSTRAINT chk_user_sessions_absolute_expires_after_created
        CHECK (absolute_expires_at > created_at),
    CONSTRAINT chk_user_sessions_idle_not_after_absolute
        CHECK (idle_expires_at <= absolute_expires_at),
    CONSTRAINT chk_user_sessions_revoked_at
        CHECK (
            (status = 'REVOKED' AND revoked_at IS NOT NULL)
            OR (status <> 'REVOKED' AND revoked_at IS NULL)
        )
);

-- Phục vụ truy vấn danh sách Session của một người dùng, mới nhất trước.
CREATE INDEX idx_user_sessions_user_id_created_at
    ON user_sessions (user_id, created_at DESC);


-- Lưu hash của từng Refresh Token trong một Session.
-- Không lưu Refresh Token gốc; token_hash là SHA-256 dạng hex (64 ký tự).
-- Thời hạn sử dụng Refresh Token được quản lý bởi idle_expires_at và
-- absolute_expires_at của Session, vì vậy bảng này không có expires_at riêng.
CREATE TABLE refresh_tokens (
    id          BIGSERIAL PRIMARY KEY,
    session_id  BIGINT      NOT NULL REFERENCES user_sessions(id) ON DELETE CASCADE,
    token_hash  VARCHAR(64) NOT NULL UNIQUE,
    status      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    used_at     TIMESTAMP   NULL,

    CONSTRAINT chk_refresh_tokens_status
        CHECK (status IN ('ACTIVE', 'USED', 'REVOKED')),
    CONSTRAINT chk_refresh_tokens_used_at
        CHECK (
            (status = 'USED' AND used_at IS NOT NULL)
            OR (status <> 'USED' AND used_at IS NULL)
        )
);

-- Hỗ trợ truy vấn lịch sử Refresh Token và thao tác theo Session.
CREATE INDEX idx_refresh_tokens_session_id
    ON refresh_tokens (session_id);

-- Strict Rotation: mỗi Session chỉ được có tối đa một Refresh Token ACTIVE.
-- Có thể có 0 token ACTIVE khi Session đã Logout hoặc bị thu hồi.
CREATE UNIQUE INDEX uq_refresh_tokens_one_active_per_session
    ON refresh_tokens (session_id)
    WHERE status = 'ACTIVE';

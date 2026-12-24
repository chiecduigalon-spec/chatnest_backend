-- V2: lưu thông tin ảnh/file người dùng gửi (nội dung file nằm trong thư mục app.upload.dir).
-- Phòng và tin nhắn do bảng rooms / messages của V1 + JPA đảm nhiệm nên không tạo thêm ở đây.
CREATE TABLE IF NOT EXISTS chat_files (
    id            VARCHAR(36) PRIMARY KEY,
    room_id       VARCHAR(16) NOT NULL REFERENCES rooms (id) ON DELETE CASCADE,
    name          VARCHAR(255) NOT NULL,
    size          BIGINT NOT NULL,
    kind          VARCHAR(10) NOT NULL,
    stored_name   VARCHAR(80) NOT NULL,
    content_type  VARCHAR(100) NOT NULL,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_chat_files_room ON chat_files (room_id);

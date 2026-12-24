-- V4: kết bạn.
-- Mỗi cặp người dùng chỉ có đúng một dòng (dù ai gửi lời mời trước), nên không thể có hai dòng ngược chiều.
CREATE TABLE IF NOT EXISTS friendships (
    id            BIGSERIAL PRIMARY KEY,
    requester_id  VARCHAR(10) NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    addressee_id  VARCHAR(10) NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    status        VARCHAR(10) NOT NULL DEFAULT 'PENDING',
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    responded_at  TIMESTAMP WITH TIME ZONE,
    CONSTRAINT ck_friend_not_self CHECK (requester_id <> addressee_id),
    CONSTRAINT ck_friend_status CHECK (status IN ('PENDING', 'ACCEPTED'))
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_friend_pair
    ON friendships (LEAST(requester_id, addressee_id), GREATEST(requester_id, addressee_id));
CREATE INDEX IF NOT EXISTS idx_friend_addressee ON friendships (addressee_id, status);
CREATE INDEX IF NOT EXISTS idx_friend_requester ON friendships (requester_id, status);

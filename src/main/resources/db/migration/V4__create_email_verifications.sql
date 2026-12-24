CREATE TABLE email_verifications (
    user_id VARCHAR(10) PRIMARY KEY,

    code_hash VARCHAR(64) NOT NULL,

    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,

    attempts INTEGER NOT NULL DEFAULT 0,

    last_sent_at TIMESTAMP WITH TIME ZONE NOT NULL,

    sent_count INTEGER NOT NULL DEFAULT 1,

    sent_window_start TIMESTAMP WITH TIME ZONE NOT NULL,

    CONSTRAINT fk_email_verifications_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE
);


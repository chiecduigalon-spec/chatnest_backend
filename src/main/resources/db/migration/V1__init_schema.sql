CREATE TABLE users (
    id VARCHAR(10) PRIMARY KEY,
    username    VARCHAR(20)  NOT NULL,
    username_lower  VARCHAR(20)  NOT NULL,
    email   VARCHAR(255) NOT NULL ,
    password    VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    status VARCHAR,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_users_username_lower UNIQUE (username_lower)
);

CREATE TABLE rooms
(
    id  VARCHAR(16) PRIMARY KEY,
    name VARCHAR NOT NULL,
    password VARCHAR,
    max_limit INTEGER,
    status VARCHAR,
    ownerNickname VARCHAR(20),
    creatorId VARCHAR(10),
    created_at TIMESTAMP WITH TIME ZONE,
    last_activity_at TIMESTAMP WITH TIME ZONE
);

CREATE TABLE types (
    id INTEGER PRIMARY KEY ,
    type VARCHAR(30) NOT NULL
);

CREATE TABLE messages (
    id  VARCHAR(36)  PRIMARY KEY,
    room_id VARCHAR(16)  NOT NULL,
    user_id  VARCHAR(20)  NOT NULL,
    nickname    VARCHAR(20)    NOT NULL,
    type    VARCHAR(20)  NOT NULL,
    content VARCHAR(2000),
    sticker_id  VARCHAR(50),
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT fk_message_room FOREIGN KEY (room_id) REFERENCES rooms (id) ON DELETE CASCADE,
    CONSTRAINT fk_message_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);
CREATE INDEX idx_messages_room_created ON messages (room_id, created_at);

CREATE TABLE room_members
(
    room_id VARCHAR(16),
    user_id VARCHAR(20),
    joined_at TIMESTAMP WITH TIME ZONE,
    last_read_message_id VARCHAR,
    created_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT pk_user_member FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT pk_room_member FOREIGN KEY (room_id) REFERENCES rooms(id) ON DELETE CASCADE,
    CONSTRAINT uq_room_member UNIQUE (room_id, user_id),
    CONSTRAINT fk_last_read_user FOREIGN KEY (last_read_message_id) REFERENCES messages(id) ON DELETE CASCADE
);

CREATE TABLE reactions (
    id          BIGSERIAL PRIMARY KEY,
    message_id  VARCHAR(36) NOT NULL,
    user_id      VARCHAR(20) NOT NULL,
    emoji       VARCHAR(16) NOT NULL,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_reaction UNIQUE (message_id, user_id, emoji),
    CONSTRAINT fk_reaction_message FOREIGN KEY (message_id) REFERENCES messages (id) ON DELETE CASCADE,
    CONSTRAINT fk_reaction_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
);

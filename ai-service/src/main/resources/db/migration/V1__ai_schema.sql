-- Схема ai: история чатов бота и кэш векторов базы знаний.
CREATE TABLE IF NOT EXISTS bot_conversation (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT,
    guest_key   VARCHAR(64),
    title       VARCHAR(120),
    created_at  TIMESTAMP(6),
    updated_at  TIMESTAMP(6)
);
CREATE INDEX IF NOT EXISTS idx_bot_conv_user  ON bot_conversation (user_id);
CREATE INDEX IF NOT EXISTS idx_bot_conv_guest ON bot_conversation (guest_key);

CREATE TABLE IF NOT EXISTS bot_message (
    id              BIGSERIAL PRIMARY KEY,
    conversation_id BIGINT      NOT NULL,
    role            VARCHAR(10) NOT NULL,
    text            VARCHAR(4000),
    sources         VARCHAR(1500),
    created_at      TIMESTAMP(6)
);
CREATE INDEX IF NOT EXISTS idx_bot_msg_conv ON bot_message (conversation_id);

CREATE TABLE IF NOT EXISTS bot_embedding (
    chunk_key VARCHAR(120) PRIMARY KEY,
    hash      VARCHAR(64),
    vector    TEXT
);

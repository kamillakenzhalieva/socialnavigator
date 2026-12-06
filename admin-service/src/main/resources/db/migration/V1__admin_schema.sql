-- Схема admin: собственные таблицы микросервиса администрирования.
-- Таблицы основного сервиса (users, markers, reviews, ...) живут в схеме public и принадлежат основному сервису.

CREATE TABLE IF NOT EXISTS admin_notifications (
    id         BIGSERIAL PRIMARY KEY,
    type       VARCHAR(40)  NOT NULL,
    text       VARCHAR(500) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL
);

CREATE TABLE IF NOT EXISTS import_runs (
    id           BIGSERIAL PRIMARY KEY,
    started_at   TIMESTAMP(6),
    finished_at  TIMESTAMP(6),
    trigger_type VARCHAR(20),
    status       VARCHAR(20),
    fetched      INTEGER NOT NULL DEFAULT 0,
    added        INTEGER NOT NULL DEFAULT 0,
    duplicates   INTEGER NOT NULL DEFAULT 0,
    rejected     INTEGER NOT NULL DEFAULT 0,
    opened       INTEGER,
    ai_calls     INTEGER,
    message      VARCHAR(1000)
);

CREATE TABLE IF NOT EXISTS imported_vacancies (
    id                BIGSERIAL PRIMARY KEY,
    source            VARCHAR(20)   NOT NULL,
    external_id       VARCHAR(200)  NOT NULL,
    title             VARCHAR(300),
    person_name       VARCHAR(300),
    category          VARCHAR(30),
    city              VARCHAR(200),
    snippet           VARCHAR(1500),
    ai_summary        VARCHAR(1000),
    ai_tags           VARCHAR(400),
    contacted_by_id   BIGINT,
    contacted_by_name VARCHAR(120),
    contacted_at      TIMESTAMP(6),
    answered_at       TIMESTAMP(6),
    relevance         INTEGER       NOT NULL DEFAULT 0,
    source_url        VARCHAR(1000),
    section           VARCHAR(60),
    reject_reason     VARCHAR(200),
    status            VARCHAR(20)   NOT NULL,
    found_at          TIMESTAMP(6)  NOT NULL,
    CONSTRAINT uk_imported_source_external UNIQUE (source, external_id)
);

CREATE TABLE IF NOT EXISTS import_hidden (
    id         BIGSERIAL PRIMARY KEY,
    vacancy_id BIGINT NOT NULL,
    admin_id   BIGINT NOT NULL,
    hidden_at  TIMESTAMP(6),
    CONSTRAINT uk_import_hidden UNIQUE (vacancy_id, admin_id)
);

CREATE TABLE IF NOT EXISTS review_ai_check (
    review_id  BIGINT PRIMARY KEY,
    flagged    BOOLEAN NOT NULL DEFAULT FALSE,
    words      VARCHAR(600),
    checked_at TIMESTAMP(6)
);

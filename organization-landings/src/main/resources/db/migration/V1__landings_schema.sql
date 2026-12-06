-- The main service owns the tables in public; this migration creates only landings objects.
-- Idempotent so a locally precreated schema can be registered by Flyway at first start.
CREATE SCHEMA IF NOT EXISTS landings;

CREATE TABLE IF NOT EXISTS landings.landing (
    id UUID PRIMARY KEY,
    provider_id BIGINT NOT NULL UNIQUE,
    created_by_user_id BIGINT NOT NULL,
    slug VARCHAR(120) UNIQUE,
    published_revision_id UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_landing_provider FOREIGN KEY (provider_id)
        REFERENCES public.provider_profiles(id),
    CONSTRAINT fk_landing_creator FOREIGN KEY (created_by_user_id)
        REFERENCES public.users(id),
    CONSTRAINT ck_landing_slug CHECK (slug IS NULL OR slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$')
);

CREATE TABLE IF NOT EXISTS landings.landing_draft (
    landing_id UUID PRIMARY KEY REFERENCES landings.landing(id) ON DELETE CASCADE,
    document JSONB NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    updated_by_user_id BIGINT NOT NULL REFERENCES public.users(id),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_draft_document_object CHECK (jsonb_typeof(document) = 'object'),
    CONSTRAINT ck_draft_version CHECK (version >= 0)
);

CREATE TABLE IF NOT EXISTS landings.landing_revision (
    id UUID PRIMARY KEY,
    landing_id UUID NOT NULL REFERENCES landings.landing(id) ON DELETE CASCADE,
    revision_number INTEGER NOT NULL,
    document JSONB NOT NULL,
    published_by_user_id BIGINT NOT NULL REFERENCES public.users(id),
    published_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_landing_revision UNIQUE (landing_id, revision_number),
    CONSTRAINT uq_landing_revision_identity UNIQUE (landing_id, id),
    CONSTRAINT ck_revision_document_object CHECK (jsonb_typeof(document) = 'object')
);

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'fk_landing_published_revision'
          AND conrelid = 'landings.landing'::regclass
    ) THEN
        ALTER TABLE landings.landing
            ADD CONSTRAINT fk_landing_published_revision
            FOREIGN KEY (id, published_revision_id)
            REFERENCES landings.landing_revision(landing_id, id);
    END IF;
END
$$;

CREATE INDEX IF NOT EXISTS idx_landing_revision_landing ON landings.landing_revision(landing_id);

CREATE TABLE IF NOT EXISTS landings.media_asset (
    id UUID PRIMARY KEY,
    provider_id BIGINT NOT NULL REFERENCES public.provider_profiles(id),
    uploaded_by_user_id BIGINT NOT NULL REFERENCES public.users(id),
    storage_key VARCHAR(500) NOT NULL UNIQUE,
    original_filename VARCHAR(255) NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    size_bytes BIGINT NOT NULL,
    width INTEGER,
    height INTEGER,
    status VARCHAR(20) NOT NULL DEFAULT 'READY',
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_media_size CHECK (size_bytes > 0),
    CONSTRAINT ck_media_status CHECK (status IN ('READY', 'DELETED'))
);

CREATE INDEX IF NOT EXISTS idx_media_provider ON landings.media_asset(provider_id);

CREATE TABLE IF NOT EXISTS landings.revision_media (
    revision_id UUID NOT NULL REFERENCES landings.landing_revision(id) ON DELETE CASCADE,
    media_id UUID NOT NULL REFERENCES landings.media_asset(id),
    PRIMARY KEY (revision_id, media_id)
);

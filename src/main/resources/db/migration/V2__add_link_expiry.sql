-- V2 brownfield (FR-08, ADR-5, H-06): optional absolute expiry. Additive and backward compatible:
-- nullable with no default (metadata-only change, no table rewrite, no backfill). Existing links keep
-- NULL, meaning they never expire (AC-08.6). Status is computed from the Clock and never stored.
ALTER TABLE short_link
    ADD COLUMN expires_at TIMESTAMPTZ NULL,
    ADD CONSTRAINT ck_short_link_expires_after_created
        CHECK (expires_at IS NULL OR expires_at > created_at);

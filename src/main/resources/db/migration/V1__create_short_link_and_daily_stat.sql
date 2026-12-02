-- V1 baseline schema (docs/architecture.md §4). Applied migrations are immutable; add new V<n> files instead.

CREATE TABLE short_link (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    short_code       VARCHAR(7)    NOT NULL,
    original_url     VARCHAR(2048) NOT NULL,
    created_at       TIMESTAMPTZ   NOT NULL,
    last_accessed_at TIMESTAMPTZ   NULL,
    total_redirects  BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT uq_short_link_short_code UNIQUE (short_code),
    CONSTRAINT ck_short_link_short_code_base62 CHECK (short_code ~ '^[0-9A-Za-z]{7}$'),
    CONSTRAINT ck_short_link_total_redirects_nonnegative CHECK (total_redirects >= 0)
);

CREATE TABLE link_daily_stat (
    link_id        BIGINT NOT NULL,
    stat_date      DATE   NOT NULL,
    redirect_count BIGINT NOT NULL,
    CONSTRAINT pk_link_daily_stat PRIMARY KEY (link_id, stat_date),
    CONSTRAINT fk_link_daily_stat_short_link FOREIGN KEY (link_id)
        REFERENCES short_link (id) ON DELETE RESTRICT,
    CONSTRAINT ck_link_daily_stat_redirect_count_nonnegative CHECK (redirect_count >= 0)
);

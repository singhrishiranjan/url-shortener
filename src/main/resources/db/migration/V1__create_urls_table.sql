CREATE TABLE urls
(
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    short_code   VARCHAR(7)  NOT NULL,
    original_url TEXT        NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at   TIMESTAMPTZ,
    click_count  BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT uq_urls_short_code UNIQUE (short_code),
    CONSTRAINT ck_urls_click_count CHECK (click_count >= 0),
    CONSTRAINT ck_urls_original_url_len CHECK (char_length(original_url) <= 2048)
);

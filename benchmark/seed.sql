-- 100,000 synthetic links. Hex characters are a subset of Base62, so every code is valid.
INSERT INTO urls (short_code, original_url)
SELECT substr(md5(random()::text || g::text), 1, 7),
       'https://example.com/benchmark/' || g
FROM generate_series(1, 100000) AS g
    ON CONFLICT (short_code) DO NOTHING;

-- Refresh the planner statistics after a bulk load.
ANALYZE urls;

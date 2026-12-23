package com.rishiranjansingh.url_shortener.cache;

import com.rishiranjansingh.url_shortener.config.CacheProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

@Component
public class UrlCache {
    private static final Logger log = LoggerFactory.getLogger(UrlCache.class);
    private static final String KEY_PREFIX = "url:";

    private final StringRedisTemplate redis;
    private final CacheProperties properties;

    public UrlCache(StringRedisTemplate redis, CacheProperties properties) {
        this.redis = redis;
        this.properties = properties;
    }

    public Optional<String> get(String code) {
        if (!properties.enabled()) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable(redis.opsForValue().get(KEY_PREFIX + code));
        } catch (RuntimeException e) {
            log.warn("Redis read failed, falling back to the database: {}", e.toString());
            return Optional.empty();
        }
    }

    public void put(String code, String originalUrl, Instant now, Instant expiresAt) {
        if (!properties.enabled()) {
            return;
        }
        Duration ttl = ttlFor(expiresAt, now);
        if (ttl.toMillis() < 1) {
            return; // already expired (or about to be): never cache it
        }
        try {
            redis.opsForValue().set(KEY_PREFIX + code, originalUrl, ttl);
        } catch (RuntimeException e) {
            log.warn("Redis write failed, continuing without caching: {}", e.toString());
        }
    }

    //The key may never outlive the link: TTL = min(default TTL, time until expiry)
    Duration ttlFor(Instant expiresAt, Instant now) {
        Duration max = properties.defaultTtl();
        if (expiresAt == null) {
            return max;
        }
        Duration remaining = Duration.between(now, expiresAt);
        return remaining.compareTo(max) < 0 ? remaining : max;
    }
}

package com.rishiranjansingh.url_shortener.api;

import com.rishiranjansingh.url_shortener.persistence.UrlMapping;

import java.time.Instant;

public record StatsResponse(
    String shortCode,
    String originalUrl,
    Instant createdAt,
    Instant expiredAt,
    long clickCount
) {
    public static StatsResponse from(UrlMapping mapping) {
        return new StatsResponse(
            mapping.getShortCode(),
            mapping.getOriginalUrl(),
            mapping.getCreatedAt(),
            mapping.getExpiresAt(),
            mapping.getClickCount());
    }
}

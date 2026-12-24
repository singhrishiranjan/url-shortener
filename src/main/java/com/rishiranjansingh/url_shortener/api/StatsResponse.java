package com.rishiranjansingh.url_shortener.api;

import com.rishiranjansingh.url_shortener.persistence.UrlMapping;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

public record StatsResponse(
    @Schema(description = "The short code")
    String shortCode,
    @Schema(description = "The original long URL")
    String originalUrl,
    @Schema(description = "The time the shortened URL was created")
    Instant createdAt,
    @Schema(description = "The time the shortened URL expires, or null if it does not expire")
    Instant expiresAt,
    @Schema(description = "The total number of times the shortened URL was clicked")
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

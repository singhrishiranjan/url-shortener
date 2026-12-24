package com.rishiranjansingh.url_shortener.api;

import com.rishiranjansingh.url_shortener.persistence.UrlMapping;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

public record CreateUrlResponse(
    @Schema(description = "The generated short code")
    String shortCode,
    @Schema(description = "The full shortened URL")
    String shortUrl,
    @Schema(description = "The original long URL")
    String originalUrl,
    @Schema(description = "The time the shortened URL was created")
    Instant createdAt,
    @Schema(description = "The time the shortened URL expires, or null if it does not expire")
    Instant expiresAt
) {
    public static CreateUrlResponse from(UrlMapping mapping, String baseUrl) {
        String base = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        return new CreateUrlResponse(
            mapping.getShortCode(),
            base + "/" + mapping.getShortCode(),
            mapping.getOriginalUrl(),
            mapping.getCreatedAt(),
            mapping.getExpiresAt());
    }

}

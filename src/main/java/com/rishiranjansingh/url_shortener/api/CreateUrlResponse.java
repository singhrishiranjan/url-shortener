package com.rishiranjansingh.url_shortener.api;

import com.rishiranjansingh.url_shortener.persistence.UrlMapping;

import java.time.Instant;

public record CreateUrlResponse(
    String shortCode,
    String shortUrl,
    String originalUrl,
    Instant createdAt,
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

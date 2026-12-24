package com.rishiranjansingh.url_shortener.api;

import com.rishiranjansingh.url_shortener.api.validation.ValidHttpUrl;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record CreateUrlRequest(
    @NotBlank
    @Size(max = 2048, message = "must be at most 2048 characters")
    @ValidHttpUrl
    @Schema(description = "The long URL (http or https, max 2048 characters)",
        example = "https://example.com/some/long/path?x=1")
    String originalUrl,

    @Future(message = "must be in the future")
    @Schema(description = "Optional expiry, ISO-8601 with offset. Omit for a link that never expires.",
        example = "2027-01-31T10:00:00Z")
    Instant expiresAt) {
}

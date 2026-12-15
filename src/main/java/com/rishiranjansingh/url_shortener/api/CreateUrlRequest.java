package com.rishiranjansingh.url_shortener.api;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record CreateUrlRequest(@NotNull String originalUrl, Instant expiresAt) {
}

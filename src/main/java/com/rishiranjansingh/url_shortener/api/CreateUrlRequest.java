package com.rishiranjansingh.url_shortener.api;

import jakarta.validation.constraints.NotBlank;

import java.time.Instant;

public record CreateUrlRequest(@NotBlank String originalUrl, Instant expiresAt) {
}

package com.rishiranjansingh.url_shortener.api;

import com.rishiranjansingh.url_shortener.api.validation.ValidHttpUrl;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record CreateUrlRequest(
    @NotBlank
    @Size(max = 2048, message = "must be at most 2048 characters")
    @ValidHttpUrl
    String originalUrl,

    @Future(message = "must be in the future")
    Instant expiresAt) {
}

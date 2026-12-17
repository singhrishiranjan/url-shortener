package com.rishiranjansingh.url_shortener.persistence;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class UrlMappingTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");

    private static UrlMapping expiringAt(Instant expiresAt) {
        return new UrlMapping("abc1234", "https://example.com", NOW.minusSeconds(3600), expiresAt);
    }

    @Test
    void neverExpiresWithoutAnExpiryTime() {
        assertThat(expiringAt(null).isExpired(NOW)).isFalse();
    }

    @Test
    void notExpiredJustBeforeTheExpiryTime() {
        assertThat(expiringAt(NOW.plusNanos(1)).isExpired(NOW)).isFalse();
    }

    @Test
    void expiredExactlyAtTheExpiryTime() {
        assertThat(expiringAt(NOW).isExpired(NOW)).isTrue();
    }

    @Test
    void expiredAfterTheExpiryTime() {
        assertThat(expiringAt(NOW.minusSeconds(1)).isExpired(NOW)).isTrue();
    }

}

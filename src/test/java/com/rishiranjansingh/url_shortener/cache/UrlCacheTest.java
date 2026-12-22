package com.rishiranjansingh.url_shortener.cache;

import com.rishiranjansingh.url_shortener.config.CacheProperties;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UrlCacheTest {
    private static final Instant NOW = Instant.parse("2026-12-18T10:00:00Z");

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> values = mock(ValueOperations.class);

    private UrlCache cache(boolean enabled) {
        return new UrlCache(redis, new CacheProperties(enabled, Duration.ofHours(24)));
    }

    // TTL rule

    @Test
    void ttlIsTheDefaultWhenTheLinkNeverExpires() {
        assertThat(cache(true).ttlFor(null, NOW)).isEqualTo(Duration.ofHours(24));
    }

    @Test
    void ttlIsTheRemainingLifetimeWhenShorterThanTheDefault() {
        assertThat(cache(true).ttlFor(NOW.plus(Duration.ofHours(1)), NOW)).isEqualTo(Duration.ofHours(1));
    }

    @Test
    void ttlIsCappedAtTheDefault() {
        assertThat(cache(true).ttlFor(NOW.plus(Duration.ofHours(48)), NOW)).isEqualTo(Duration.ofHours(24));
    }

    @Test
    void ttlIsNegativeForAlreadyExpiredLinks() {
        assertThat(cache(true).ttlFor(NOW.minusSeconds(5), NOW).isNegative()).isTrue();
    }

    // Reads and Writes

    @Test
    void getReturnsTheCachedUrl() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.get("url:abc1234")).thenReturn("https://example.com");

        assertThat(cache(true).get("abc1234")).contains("https://example.com");
    }

    @Test
    void getReturnsEmptyOnAMiss() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.get("url:abc1234")).thenReturn(null);

        assertThat(cache(true).get("abc1234")).isEmpty();
    }

    @Test
    void putStoresTheUrlWithTheComputedTtl() {
        when(redis.opsForValue()).thenReturn(values);

        cache(true).put("abc1234", "https://example.com", NOW.plus(Duration.ofHours(1)), NOW);

        verify(values).set("url:abc1234", "https://example.com", Duration.ofHours(1));
    }


    @Test
    void putSkipsLinksThatAreAlreadyExpired() {
        cache(true).put("abc1234", "https://example.com", NOW.minusSeconds(1), NOW);

        verifyNoInteractions(redis);
    }

    @Test
    void putSkipsTtlsShorterThanOneMillisecond() {
        cache(true).put("abc1234", "https://example.com", NOW.plusNanos(500_000), NOW);

        verifyNoInteractions(redis);
    }

    @Test
    void disabledCacheNeverTouchesRedis() {
        UrlCache disabled = cache(false);

        assertThat(disabled.get("abc1234")).isEmpty();
        disabled.put("abc1234", "https://example.com", null, NOW);

        verifyNoInteractions(redis);
    }

    // Failure handling

    @Test
    void aRedisFailureOnReadBecomesAMiss() {
        when(redis.opsForValue()).thenThrow(new RedisConnectionFailureException("Redis is down"));

        assertThat(cache(true).get("abc1234")).isEmpty();
    }

    @Test
    void aRedisFailureOnWriteIsSwallowed() {
        when(redis.opsForValue()).thenThrow(new RedisConnectionFailureException("Redis is down"));

        assertThatCode(() -> cache(true).put("abc1234", "https://example.com", null, NOW))
            .doesNotThrowAnyException();
    }
}

package com.rishiranjansingh.url_shortener.service;

import com.rishiranjansingh.url_shortener.cache.UrlCache;
import com.rishiranjansingh.url_shortener.persistence.UrlMapping;
import com.rishiranjansingh.url_shortener.persistence.UrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class UrlServiceLookupTest {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");

    @Mock
    UrlRepository repository;

    @Mock
    ShortCodeGenerator generator;

    @Mock
    UrlCache cache;

    UrlService service;

    @BeforeEach
    void setup() {
        service = new UrlService(repository, generator, Clock.fixed(NOW, ZoneOffset.UTC), cache);
    }

    private void stored(String code, Instant expiresAt) {
        when(repository.findByShortCode(code))
            .thenReturn(Optional.of(new UrlMapping(code, "https://example.com/target", NOW.minusSeconds(60), expiresAt)));
    }


    @Test
    void resolvesLinkWithoutExpiry() {
        stored("abc1234", null);
        assertThat(service.resolveOriginalUrl("abc1234")).isEqualTo("https://example.com/target");
    }

    @Test
    void resolvesLinkThatExpiresInTheFuture() {
        stored("abc1234", NOW.plusSeconds(1));
        assertThat(service.resolveOriginalUrl("abc1234")).isEqualTo("https://example.com/target");
    }

    @Test
    void throwsExpiredWhenExpiryIsInThePast() {
        stored("abc1234", NOW.minusSeconds(1));
        assertThatThrownBy(() -> service.resolveOriginalUrl("abc1234")).isInstanceOf(UrlExpiredException.class);
    }

    @Test
    void throwsExpiredWhenExpiryEqualsNow() {
        stored("abc1234", NOW);
        assertThatThrownBy(() -> service.resolveOriginalUrl("abc1234")).isInstanceOf(UrlExpiredException.class);
    }

    @Test
    void throwsNotFoundForUnknownCode() {
        when(repository.findByShortCode("zzzzzzz")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.resolveOriginalUrl("zzzzzzz")).isInstanceOf(UrlNotFoundException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"abc", "abcdefgh", "abc-123", "abc 123"})
    void malformedCodesAreNotFoundWithoutTouchingTheDatabase(String code) {
        assertThatThrownBy(() -> service.resolveOriginalUrl(code)).isInstanceOf(UrlNotFoundException.class);
        assertThatThrownBy(() -> service.getStats(code)).isInstanceOf(UrlNotFoundException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void statsAreAvailableEvenForExpiredLinks() {
        stored("abc1234", NOW.minusSeconds(3600));
        UrlMapping stats = service.getStats("abc1234");
        assertThat(stats.getShortCode()).isEqualTo("abc1234");
        assertThat(stats.getExpiresAt()).isEqualTo(NOW.minusSeconds(3600));
    }

    @Test
    void statsThrowNotFoundForUnknownCode() {
        when(repository.findByShortCode("zzzzzzz")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getStats("zzzzzzz")).isInstanceOf(UrlNotFoundException.class);
    }

    @Test
    void cacheHitSkipsTheDatabaseEntirely() {
        when(cache.get("abc1234")).thenReturn(Optional.of("https://cached.example/page"));

        assertThat(service.resolveOriginalUrl("abc1234")).isEqualTo("https://cached.example/page");
        verifyNoInteractions(repository);
    }

    @Test
    void cacheMissLoadsFromTheDatabaseAndPopulatesTheCache() {
        stored("abc1234", NOW.plusSeconds(600));

        service.resolveOriginalUrl("abc1234");

        verify(cache).put("abc1234", "https://example.com/target", NOW, NOW.plusSeconds(600));
    }

    @Test
    void expiredLinksAreNeverCached() {
        stored("abc1234", NOW.minusSeconds(1));

        assertThatThrownBy(() -> service.resolveOriginalUrl("abc1234")).isInstanceOf(UrlExpiredException.class);
        verify(cache, never()).put(any(), any(), any(), any());
    }

    @Test
    void statsBypassTheCache() {
        stored("abc1234", null);

        service.getStats("abc1234");

        verifyNoInteractions(cache);
    }
}

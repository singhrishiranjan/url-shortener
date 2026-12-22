package com.rishiranjansingh.url_shortener.service;

import com.rishiranjansingh.url_shortener.cache.UrlCache;
import com.rishiranjansingh.url_shortener.persistence.UrlMapping;
import com.rishiranjansingh.url_shortener.persistence.UrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class UrlServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-14T10:00:00Z");

    @Mock
    UrlRepository repository;

    @Mock
    ShortCodeGenerator generator;

    @Mock
    UrlCache cache;

    UrlService service;

    @BeforeEach
    void setUp() {
        service = new UrlService(repository, generator, Clock.fixed(NOW, ZoneOffset.UTC),  cache);
    }

    @Test
    void savesMappingWithGeneratedCodeAndCurrentTime() {

        when(generator.generate()).thenReturn("abc123");
        when(repository.saveAndFlush(any(UrlMapping.class)))
            .thenAnswer(inv -> inv.getArgument(0));

        UrlMapping result = service.create("https://example.com", null);

        assertThat(result.getShortCode()).isEqualTo("abc123");
        assertThat(result.getOriginalUrl()).isEqualTo("https://example.com");
        assertThat(result.getCreatedAt()).isEqualTo(NOW);
        assertThat(result.getExpiresAt()).isNull();
    }

    @Test
    void passesExpiryThrough() {
        Instant expiry = NOW.plusSeconds(10);
        when(generator.generate()).thenReturn("abc123");
        when(repository.saveAndFlush(any(UrlMapping.class)))
            .thenAnswer(inv -> inv.getArgument(0));
        UrlMapping result = service.create("https://example.com", expiry);

        assertThat(result.getExpiresAt()).isEqualTo(expiry);
    }

    @Test
    void retriesWithNewCodeWhenShortCodeAlreadyExists() {
        when(generator.generate()).thenReturn("taken01", "fresh02");
        when(repository.saveAndFlush(any(UrlMapping.class)))
            .thenThrow(shortCodeCollision())
            .thenAnswer(inv -> inv.getArgument(0));

        UrlMapping result = service.create("https://example.com", null);

        assertThat(result.getShortCode()).isEqualTo("fresh02");
        verify(generator, times(2)).generate();
    }

    @Test
    void givesUpAfterMaxAttempts() {
        when(generator.generate()).thenReturn("aaaaaaa");
        when(repository.saveAndFlush(any(UrlMapping.class))).thenThrow(shortCodeCollision());

        assertThatThrownBy(() -> service.create("https://example.com", null))
            .isInstanceOf(ShortCodeGenerationException.class);
        verify(generator, times(UrlService.MAX_ATTEMPTS)).generate();
    }

    @Test
    void doesNotRetryOtherIntegrityViolations() {
        when(generator.generate()).thenReturn("abc123");
        when(repository.saveAndFlush(any(UrlMapping.class)))
            .thenThrow(new DataIntegrityViolationException(
                "null value in column \"original_url\" violates not-null constraint"));

        assertThatThrownBy(() -> service.create("https://example.com", null))
            .isInstanceOf(DataIntegrityViolationException.class);
        verify(generator, times(1)).generate();
    }


    private static DataIntegrityViolationException shortCodeCollision() {
        return new DataIntegrityViolationException(
            "could not execute statement",
            new SQLException("ERROR: duplicate key value violates unique constraint \"uq_urls_short_code\""));
    }

}

package com.rishiranjansingh.url_shortener.api;

import com.rishiranjansingh.url_shortener.ratelimit.RateLimitExceededException;
import com.rishiranjansingh.url_shortener.service.ShortCodeGenerationException;
import com.rishiranjansingh.url_shortener.service.UrlExpiredException;
import com.rishiranjansingh.url_shortener.service.UrlNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private final GlobalExceptionHandler handler =
        new GlobalExceptionHandler(Clock.fixed(NOW, ZoneOffset.UTC));

    private final ServletWebRequest request =
        new ServletWebRequest(new MockHttpServletRequest("POST", "/api/urls"));

    @Test
    void shortCodeGenerationFailureBecomesCleanFiveHundred() {
        ResponseEntity<Object> response = handler.handleShortCodeGeneration(
            new ShortCodeGenerationException("internal detail 5 attempts"), request);

        ApiError body = (ApiError) response.getBody();
        assertThat(response.getStatusCode().value()).isEqualTo(500);
        assertThat(body.status()).isEqualTo(500);
        assertThat(body.error()).isEqualTo("Internal Server Error");
        assertThat(body.path()).isEqualTo("/api/urls");
        assertThat(body.timestamp()).isEqualTo(NOW);
        assertThat(body.message()).doesNotContain("internal detail");
        assertThat(body.fieldErrors()).isNull();
    }

    @Test
    void unexpectedExceptionNeverLeaksItsMessage() {
        ResponseEntity<Object> response = handler.handleUnexpected(
            new IllegalStateException("password=secret jdbc:postgresql://db"), request);

        ApiError body = (ApiError) response.getBody();
        assertThat(response.getStatusCode().value()).isEqualTo(500);
        assertThat(body.message()).isEqualTo("An unexpected error occurred.");
    }

    @Test
    void notFoundIsMappedTo404() {
        ResponseEntity<Object> response = handler.handleUrlNotFound(
            new UrlNotFoundException(), request);

        ApiError body = (ApiError) response.getBody();
        assertThat(response.getStatusCode().value()).isEqualTo(404);
        assertThat(body.error()).isEqualTo("Not Found");
        assertThat(body.message()).isEqualTo("Short link not found");
    }

    @Test
    void expiredIsMappedTo410() {
        ResponseEntity<Object> response = handler.handleUrlExpired(
            new UrlExpiredException(), request);

        ApiError body = (ApiError) response.getBody();
        assertThat(response.getStatusCode().value()).isEqualTo(410);
        assertThat(body.error()).isEqualTo("Gone");
        assertThat(body.message()).isEqualTo("Short link has expired");
    }

    @Test
    void rateLimitIsMappedTo429WithRetryAfter() {
        ResponseEntity<Object> response = handler.handleRateLimitExceeded(
            new RateLimitExceededException(17), request);

        ApiError body = (ApiError) response.getBody();
        assertThat(response.getStatusCode().value()).isEqualTo(429);
        assertThat(response.getHeaders().getFirst("Retry-After")).isEqualTo("17");
        assertThat(body.error()).isEqualTo("Too Many Requests");
    }
}

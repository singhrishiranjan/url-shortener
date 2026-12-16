package com.rishiranjansingh.url_shortener.api;

import com.rishiranjansingh.url_shortener.config.AppProperties;
import com.rishiranjansingh.url_shortener.persistence.UrlMapping;
import com.rishiranjansingh.url_shortener.service.UrlService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.net.URI;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UrlControllerTest {

    @Test
    void createsUrlResponse() {
        String originalUrl = "https://example.com/hello";
        UrlService urlService = mock(UrlService.class);
        UrlMapping mapping = new UrlMapping(
            "abc1234",
            originalUrl,
            Instant.parse("2026-12-15T20:00:00Z"),
            null);
        when(urlService.create(originalUrl, null)).thenReturn(mapping);
        UrlController controller = new UrlController(
            urlService, new AppProperties("http://localhost:8080"));

        var response = controller.create(new CreateUrlRequest(originalUrl, null));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getHeaders().getLocation()).isEqualTo(URI.create("/api/urls/abc1234/stats"));
        assertThat(response.getBody())
            .usingRecursiveComparison()
            .isEqualTo(new CreateUrlResponse(
                "abc1234",
                "http://localhost:8080/abc1234",
                originalUrl,
                mapping.getCreatedAt(),
                null));
        verify(urlService).create(originalUrl, null);
    }
}

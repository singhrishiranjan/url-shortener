package com.rishiranjansingh.url_shortener.api;

import com.rishiranjansingh.url_shortener.config.AppProperties;
import com.rishiranjansingh.url_shortener.persistence.UrlMapping;
import com.rishiranjansingh.url_shortener.service.UrlService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequestMapping("/api/urls/")
public class UrlController {
    private final UrlService urlService;
    private final AppProperties properties;

    public UrlController(UrlService urlService, AppProperties properties) {
        this.urlService = urlService;
        this.properties = properties;
    }

    @PostMapping
    public ResponseEntity<CreateUrlResponse> create(@Valid @RequestBody CreateUrlRequest request){
        UrlMapping created = urlService.create(
            request.originalUrl(),
            request.expiresAt()
        );
        URI location = URI.create("/api/urls/" + created.getShortCode() + "/stats");

        return ResponseEntity.created(location)
            .body(CreateUrlResponse.from(created, properties.baseUrl()));
    }
}

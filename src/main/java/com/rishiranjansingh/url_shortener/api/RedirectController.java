package com.rishiranjansingh.url_shortener.api;

import com.rishiranjansingh.url_shortener.service.UrlService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
public class RedirectController {
    private final UrlService urlService;

    public RedirectController(UrlService urlService) {
        this.urlService = urlService;
    }

    @GetMapping("/{code:[0-9a-zA-Z]+}")
    public ResponseEntity<Void> redirect(@PathVariable("code") String code) {
        String target = urlService.resolveOriginalUrl(code);
        return ResponseEntity.status(HttpStatus.FOUND)
            .location(URI.create(target))
            .cacheControl(CacheControl.noStore())
            .build();
    }
}

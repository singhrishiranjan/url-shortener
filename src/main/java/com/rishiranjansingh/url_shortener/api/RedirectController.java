package com.rishiranjansingh.url_shortener.api;

import com.rishiranjansingh.url_shortener.analytics.ClickRecorder;
import com.rishiranjansingh.url_shortener.service.UrlService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
public class RedirectController {
    private final UrlService urlService;
    private final ClickRecorder clickRecorder;

    public RedirectController(UrlService urlService, ClickRecorder clickRecorder) {

        this.urlService = urlService;
        this.clickRecorder = clickRecorder;
    }

    @GetMapping("/{code:[0-9a-zA-Z]+}")
    public ResponseEntity<Void> redirect(@PathVariable("code") String code, HttpServletRequest request) {
        String target = urlService.resolveOriginalUrl(code);

        if (!HttpMethod.HEAD.matches(request.getMethod())) {
            clickRecorder.recordClick(code);
        }

        return ResponseEntity.status(HttpStatus.FOUND)
            .location(URI.create(target))
            .cacheControl(CacheControl.noStore())
            .build();
    }
}

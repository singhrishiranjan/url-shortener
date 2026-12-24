package com.rishiranjansingh.url_shortener.analytics;

import com.rishiranjansingh.url_shortener.persistence.UrlRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
public class ClickRecorder {
    private final UrlRepository repository;

    public ClickRecorder(UrlRepository repository) {
        this.repository = repository;
    }

    @Async("clickExecutor")
    public void recordClick(String code) {
        repository.incrementClickCount(code);
    }
}

package com.rishiranjansingh.url_shortener.service;

import com.rishiranjansingh.url_shortener.cache.UrlCache;
import com.rishiranjansingh.url_shortener.persistence.UrlMapping;
import com.rishiranjansingh.url_shortener.persistence.UrlRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;


@Service
public class UrlService {
    public static final Logger log = LoggerFactory.getLogger(UrlService.class.getName());
    static final int MAX_ATTEMPTS = 5;
    static final String SHORT_CODE_CONSTRAINT = "uq_urls_short_code";

    private final UrlRepository repository;
    private final ShortCodeGenerator generator;
    private final Clock clock;
    private final UrlCache cache;

    public UrlService(UrlRepository repository, ShortCodeGenerator generator, Clock clock, UrlCache cache) {
        this.repository = repository;
        this.generator = generator;
        this.clock = clock;
        this.cache = cache;

    }

    public UrlMapping create(String originalUrl, Instant expiresAt) {

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            String shortCode = generator.generate();

            try {
                Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
                return repository.saveAndFlush(new UrlMapping(shortCode, originalUrl, now, expiresAt));
            } catch (DataIntegrityViolationException e) {
                if (!isShortCodeCollision(e)) {
                    throw e;
                } else log.warn("Short code collision on attempt {}/{}", attempt, MAX_ATTEMPTS);
            }
        }

        throw new ShortCodeGenerationException(
            "Could not generate a unique short code after " + MAX_ATTEMPTS + " attempts");
    }


    public String resolveOriginalUrl(String code) {
        if (!ShortCode.isValid(code)) {
            throw new UrlNotFoundException();
        }

        Optional<String> cached = cache.get(code);
        if (cached.isPresent()) {
            return cached.get();
        }

        UrlMapping mapping = repository.findByShortCode(code).orElseThrow(UrlNotFoundException::new);
        Instant now = clock.instant();
        if (mapping.isExpired(now)) {
            throw new UrlExpiredException();
        }

        cache.put(code, mapping.getOriginalUrl(), now, mapping.getExpiresAt());
        return mapping.getOriginalUrl();
    }

    @Transactional(readOnly = true)
    public UrlMapping getStats(String code) {
        return findOrThrow(code);
    }


    private static Boolean isShortCodeCollision(DataIntegrityViolationException e) {
        Throwable rootCause = NestedExceptionUtils.getMostSpecificCause(e);
        String message = rootCause.getMessage();
        return message != null && message.contains(SHORT_CODE_CONSTRAINT);
    }

    private UrlMapping findOrThrow(String code) {
        if (!ShortCode.isValid(code)) {
            throw new UrlNotFoundException();
        }
        return repository.findByShortCode(code).orElseThrow(UrlNotFoundException::new);
    }

}

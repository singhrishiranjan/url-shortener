package com.rishiranjansingh.url_shortener.config;


import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

@ConfigurationProperties(prefix = "app.cache")
public record CacheProperties(
    @DefaultValue("true")
    boolean enabled,
    @DefaultValue("24h")
    Duration defaultTtl
) {
}

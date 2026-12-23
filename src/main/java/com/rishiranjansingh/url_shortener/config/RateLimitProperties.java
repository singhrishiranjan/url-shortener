package com.rishiranjansingh.url_shortener.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "app.ratelimit")
public record RateLimitProperties(
    @DefaultValue("true")
    boolean enabled,
    @DefaultValue("20")
    int createPerMinute,
    @DefaultValue("100")
    int defaultPerMinute
) {
}

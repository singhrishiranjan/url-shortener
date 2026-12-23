package com.rishiranjansingh.url_shortener.ratelimit;

import com.rishiranjansingh.url_shortener.config.RateLimitProperties;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

public class RateLimiterTest {
    @Test
    void aDisabledLimiterAllowsEverythingWithoutTouchingRedis() {
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        RateLimiter limiter = new RateLimiter(redis, new RateLimitProperties(false, 1, 1));

        assertThat(limiter.check("create", "1.2.3.4", 1).allowed()).isTrue();
        verifyNoInteractions(redis);
    }
}

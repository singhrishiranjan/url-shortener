package com.rishiranjansingh.url_shortener.ratelimit;

import com.rishiranjansingh.url_shortener.config.RateLimitProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Component
public class RateLimiter {
    public record Decision(boolean allowed, long retryAfterSeconds) {
        public static Decision allow() {
            return new Decision(true, 0);
        }

        public static Decision deny(long retryAfterSeconds) {
            return new Decision(false, retryAfterSeconds);
        }
    }

    private static final Logger log = LoggerFactory.getLogger(RateLimiter.class);
    private static final Duration WINDOW = Duration.ofMinutes(1);

    private static final String INCREMENT_SCRIPT = """
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then
              redis.call('EXPIRE', KEYS[1], ARGV[1])
            end
            return count
    """;

    private static final DefaultRedisScript<Long> SCRIPT =
        new DefaultRedisScript<>(INCREMENT_SCRIPT, Long.class);

    private final StringRedisTemplate redis;
    private final RateLimitProperties properties;

    public RateLimiter(StringRedisTemplate redis, RateLimitProperties properties) {
        this.redis = redis;
        this.properties = properties;
    }

    public Decision check(String bucket, String clientIp, int limit) {
        if (!properties.enabled()) {
            return Decision.allow();
        }
        String key = "rl:" + bucket + ":" + clientIp;
        try {
            Long count = redis.execute(SCRIPT, List.of(key), String.valueOf(WINDOW.toSeconds()));
            if (count <= limit) {
                return Decision.allow();
            }
            Long ttl = redis.getExpire(key, TimeUnit.SECONDS);
            long retryAfter = (ttl == null || ttl < 1) ? WINDOW.toSeconds() : ttl;
            return Decision.deny(retryAfter);
        } catch (RuntimeException e) {
            log.warn("Rate limiter unavailable, allowing the request: {}", e.toString());
            return Decision.allow();
        }
    }

}

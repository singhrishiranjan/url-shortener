package com.rishiranjansingh.url_shortener.ratelimit;

import com.rishiranjansingh.url_shortener.config.RateLimitProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class RateLimitInterceptor implements HandlerInterceptor {
    private final RateLimiter limiter;
    private final RateLimitProperties properties;

    public RateLimitInterceptor(RateLimiter limiter, RateLimitProperties properties) {
        this.limiter = limiter;
        this.properties = properties;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        boolean isCreate = "POST".equals(request.getMethod()) && "/api/urls".equals(request.getRequestURI());
        String bucket = isCreate ? "create" : "default";
        int limit = isCreate ? properties.createPerMinute() : properties.defaultPerMinute();

        RateLimiter.Decision decision = limiter.check(bucket, request.getRemoteAddr(), limit);
        if (!decision.allowed()) {
            throw new RateLimitExceededException(decision.retryAfterSeconds());
        }
        return true;
    }

}

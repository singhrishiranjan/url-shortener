package com.rishiranjansingh.url_shortener.ratelimit;

import com.rishiranjansingh.url_shortener.config.RateLimitProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

public class RateLimitInterceptorTest {
    private final RateLimiter limiter = mock(RateLimiter.class);
    private final RateLimitInterceptor interceptor =
        new RateLimitInterceptor(limiter, new RateLimitProperties(true, 20, 100));

    private static MockHttpServletRequest request(String method, String uri) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
        request.setRemoteAddr("203.0.113.7");
        return request;
    }

    @Test
    void creatingLinksUsesTheCreateBucket() {
        when(limiter.check("create", "203.0.113.7", 20)).thenReturn(RateLimiter.Decision.allow());

        boolean proceed = interceptor.preHandle(request("POST", "/api/urls"), new MockHttpServletResponse(), new Object());

        assertThat(proceed).isTrue();
        verify(limiter).check("create", "203.0.113.7", 20);
    }

    @Test
    void redirectsAndStatsUseTheDefaultBucket() {
        when(limiter.check("default", "203.0.113.7", 100)).thenReturn(RateLimiter.Decision.allow());

        interceptor.preHandle(request("GET", "/abc1234"), new MockHttpServletResponse(), new Object());
        interceptor.preHandle(request("GET", "/api/urls/abc1234/stats"), new MockHttpServletResponse(), new Object());

        verify(limiter, org.mockito.Mockito.times(2)).check("default", "203.0.113.7", 100);
    }

    @Test
    void aDeniedDecisionBecomesAnExceptionCarryingRetryAfter() {
        when(limiter.check("create", "203.0.113.7", 20)).thenReturn(RateLimiter.Decision.deny(42));

        assertThatThrownBy(() ->
            interceptor.preHandle(request("POST", "/api/urls"), new MockHttpServletResponse(), new Object()))
            .isInstanceOf(RateLimitExceededException.class)
            .extracting("retryAfterSeconds")
            .isEqualTo(42L);
    }
}

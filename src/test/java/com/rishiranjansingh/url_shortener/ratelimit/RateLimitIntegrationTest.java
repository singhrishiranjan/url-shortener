package com.rishiranjansingh.url_shortener.ratelimit;

import com.rishiranjansingh.url_shortener.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@TestPropertySource(properties = {
    "app.ratelimit.enabled=true",
    "app.ratelimit.create-per-minute=3",
    "app.ratelimit.default-per-minute=5"
})
public class RateLimitIntegrationTest extends AbstractIntegrationTest {
    private static final String BODY = "{\"originalUrl\":\"https://example.com/page\"}";

    private ResultActions postFrom(String ip) throws Exception {
        return mockMvc.perform(post("/api/urls")
            .contentType(MediaType.APPLICATION_JSON)
            .content(BODY)
            .with(request -> {
                request.setRemoteAddr(ip);
                return request;
            }));
    }

    private ResultActions getFrom(String ip, String path) throws Exception {
        return mockMvc.perform(get(path).with(request -> {
            request.setRemoteAddr(ip);
            return request;
        }));
    }

    @Test
    void theFourthCreateWithinAMinuteIsRejected() throws Exception {
        for (int i = 0; i < 3; i++) {
            postFrom("10.0.0.1").andExpect(status().isCreated());
        }

        MvcResult result = postFrom("10.0.0.1")
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.status").value(429))
            .andExpect(jsonPath("$.error").value("Too Many Requests"))
            .andExpect(header().exists("Retry-After"))
            .andReturn();

        long retryAfter = Long.parseLong(result.getResponse().getHeader("Retry-After"));
        assertThat(retryAfter).isBetween(1L, 60L);
        assertThat(repository.count()).isEqualTo(3); // the rejected request created nothing
    }

    @Test
    void theSixthRedirectWithinAMinuteIsRejected() throws Exception {
        seed("live001", "https://example.com/target", null);

        for (int i = 0; i < 5; i++) {
            getFrom("10.0.0.1", "/live001").andExpect(status().isFound());
        }

        getFrom("10.0.0.1", "/live001")
            .andExpect(status().isTooManyRequests())
            .andExpect(header().doesNotExist("Location"));
    }

    @Test
    void differentClientsHaveSeparateCounters() throws Exception {
        for (int i = 0; i < 3; i++) {
            postFrom("10.0.0.1").andExpect(status().isCreated());
        }
        postFrom("10.0.0.1").andExpect(status().isTooManyRequests());

        postFrom("10.0.0.2").andExpect(status().isCreated());
    }

    @Test
    void createsAndRedirectsAreCountedSeparately() throws Exception {
        seed("live001", "https://example.com/target", null);
        for (int i = 0; i < 4; i++) {
            postFrom("10.0.0.1"); // exhaust the create bucket
        }

        getFrom("10.0.0.1", "/live001").andExpect(status().isFound());
    }

    @Test
    void theCounterExpiresWithinTheWindow() throws Exception {
        postFrom("10.0.0.1").andExpect(status().isCreated());

        assertThat(redis.getExpire("rl:create:10.0.0.1", TimeUnit.SECONDS)).isBetween(1L, 60L);
    }
}

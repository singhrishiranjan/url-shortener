package com.rishiranjansingh.url_shortener.analytics;

import com.rishiranjansingh.url_shortener.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.testcontainers.shaded.org.awaitility.Awaitility.await;

public class ClickCountingIntegrationTest extends AbstractIntegrationTest {

    private long clicksOf(String code) {
        return repository.findByShortCode(code).orElseThrow().getClickCount();
    }

    @Test
    void fiftyParallelRedirectsAreAllCounted() throws Exception {
        seed("live001", "https://example.com/target", null);

        ExecutorService pool = Executors.newFixedThreadPool(10);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < 50; i++) {
                results.add(pool.submit(() ->
                    mockMvc.perform(get("/live001")).andReturn().getResponse().getStatus()));
            }
            for (Future<Integer> result : results) {
                assertThat(result.get(30, TimeUnit.SECONDS)).isEqualTo(302);
            }
        } finally {
            pool.shutdownNow();
        }

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() ->
            assertThat(clicksOf("live001")).isEqualTo(50));
    }

    @Test
    void headRequestsAreNotCounted() throws Exception {
        seed("live001", "https://example.com/target", null);

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(head("/live001")).andExpect(status().isFound());
        }
        mockMvc.perform(get("/live001")).andExpect(status().isFound());

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
            assertThat(clicksOf("live001")).isEqualTo(1));
        // ...and it must stay at 1 (late-arriving HEAD counts would push it up)
        await().during(Duration.ofMillis(500)).atMost(Duration.ofSeconds(3)).untilAsserted(() ->
            assertThat(clicksOf("live001")).isEqualTo(1));
    }

    @Test
    void expiredAndUnknownLinksAreNotCounted() throws Exception {
        seed("expire1", "https://example.com/old", clock.instant().minusSeconds(60));

        mockMvc.perform(get("/expire1")).andExpect(status().isGone());
        mockMvc.perform(get("/zzzzzzz")).andExpect(status().isNotFound());

        await().during(Duration.ofMillis(500)).atMost(Duration.ofSeconds(3)).untilAsserted(() ->
            assertThat(clicksOf("expire1")).isZero());
    }

    @Test
    void statsReflectTheClicks() throws Exception {
        seed("live001", "https://example.com/target", null);

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(get("/live001")).andExpect(status().isFound());
        }

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() ->
            mockMvc.perform(get("/api/urls/live001/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clickCount").value(3)));
    }

}

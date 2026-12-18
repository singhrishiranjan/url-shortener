package com.rishiranjansingh.url_shortener.api;

import com.rishiranjansingh.url_shortener.AbstractIntegrationTest;
import com.rishiranjansingh.url_shortener.persistence.UrlMapping;
import org.junit.jupiter.api.Test;
import org.testcontainers.shaded.com.google.common.collect.Range;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class EdgeCaseIntegrationTest extends AbstractIntegrationTest {

//  HEAD requests behave like GET requests
    @Test
    void headRequestsGetTheSameRedirectAsGet() throws Exception {
        seed("live001", "https://example.com/target", null);

        mockMvc.perform(head("/live001"))
            .andExpect(status().isFound())
            .andExpect(header().string("Location", "https://example.com/target"));
    }

//  Trailing slash is not treated as the same resource
    @Test
    void trailingSlashIsNotTreatedAsTheSameLink() throws Exception {
        seed("live001", "https://example.com/target", null);

        mockMvc.perform(get("/live001/"))
            .andExpect(status().isNotFound());
    }

//  Non-ASCII characters are encoded in the Location header
    @Test
    void nonAsciiCharactersAreEncodedInTheLocationHeader() throws Exception {
        postJson("{\"originalUrl\":\"https://example.com/caf\u00e9?q=1\"}")
            .andExpect(status().isCreated());
        String code = repository.findAll().getFirst().getShortCode();

        mockMvc.perform(get("/" + code))
            .andExpect(status().isFound())
            .andExpect(header().string("Location", "https://example.com/caf%C3%A9?q=1"));
    }

//  Already-encoded URLs are not encoded twice
    @Test
    void alreadyEncodedUrlsAreNotEncodedTwice() throws Exception {
        seed("encode1", "https://example.com/a%20b?x=%C3%A9#frag", null);

        mockMvc.perform(get("/encode1"))
            .andExpect(status().isFound())
            .andExpect(header().string("Location", "https://example.com/a%20b?x=%C3%A9#frag"));
    }

//  Link stops redirecting after its expiration time
    @Test
    void linkStopsRedirectingOnceItsRealExpiryTimePasses() throws Exception {
        seed("timed01", "https://example.com/timed", clock.instant().plusSeconds(3));

        mockMvc.perform(get("/timed01")).andExpect(status().isFound());

        await().atMost(Duration.ofSeconds(10))
            .pollInterval(Duration.ofMillis(250))
            .untilAsserted(() -> mockMvc.perform(get("/timed01")).andExpect(status().isGone()));
    }

//  Concurrent creations all succeed with distinct codes
    @Test
    void concurrentCreationsAllSucceedWithDistinctCodes() throws Exception {
        int requests = 100;
        ExecutorService pool = Executors.newFixedThreadPool(16);
        try {
            List<Future<Integer>> results = new ArrayList<>();
            for (int i = 0; i < requests; i++) {
                String json = "{\"originalUrl\":\"https://example.com/page/" + i + "\"}";
                results.add(pool.submit(() -> postJson(json).andReturn().getResponse().getStatus()));
            }
            for (Future<Integer> result : results) {
                assertThat(result.get(30, TimeUnit.SECONDS)).isEqualTo(201);
            }
        } finally {
            pool.shutdownNow();
        }

        List<String> codes = repository.findAll().stream().map(UrlMapping::getShortCode).toList();
        assertThat(codes).hasSize(requests);
        assertThat(codes).doesNotHaveDuplicates();
        assertThat(codes).allMatch(code -> code.matches("[0-9A-Za-z]{7}"));
    }
}

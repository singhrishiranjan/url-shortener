package com.rishiranjansingh.url_shortener.cache;

import com.rishiranjansingh.url_shortener.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class CacheIntegrationTest extends AbstractIntegrationTest {
    @Test
    void firstRedirectPopulatesTheCacheWithATtlBoundedByTheLinkLifetime() throws Exception {
        seed("live001", "https://example.com/target", clock.instant().plusSeconds(3600));
        assertThat(redis.hasKey("url:live001")).isFalse();

        mockMvc.perform(get("/live001")).andExpect(status().isFound());

        assertThat(redis.opsForValue().get("url:live001")).isEqualTo("https://example.com/target");
        assertThat(redis.getExpire("url:live001", TimeUnit.SECONDS)).isBetween(1L, 3600L);
    }

    @Test
    void linksWithoutAnExpiryUseTheDefaultTtl() throws Exception {
        seed("noexp01", "https://example.com/forever", null);

        mockMvc.perform(get("/noexp01")).andExpect(status().isFound());

        assertThat(redis.getExpire("url:noexp01", TimeUnit.SECONDS)).isBetween(86_000L, 86_400L);
    }

    // proves that a cache hit never reaches the database.
    @Test
    void secondRedirectIsServedFromTheCacheWithoutTheDatabase() throws Exception {
        seed("live001", "https://example.com/target", null);
        mockMvc.perform(get("/live001")).andExpect(status().isFound());

        repository.deleteAll();

        mockMvc.perform(get("/live001"))
            .andExpect(status().isFound())
            .andExpect(header().string("Location", "https://example.com/target"));
    }

    @Test
    void expiredLinksAreNeverCached() throws Exception {
        seed("expire1", "https://example.com/old", clock.instant().minusSeconds(60));

        mockMvc.perform(get("/expire1")).andExpect(status().isGone());

        assertThat(redis.hasKey("url:expire1")).isFalse();
    }

    @Test
    void unknownCodesAreNotCached() throws Exception {
        mockMvc.perform(get("/zzzzzzz")).andExpect(status().isNotFound());

        assertThat(redis.keys("url:*")).isEmpty();
    }
}

package com.rishiranjansingh.url_shortener.api;

import com.jayway.jsonpath.JsonPath;
import com.rishiranjansingh.url_shortener.TestcontainersConfiguration;
import com.rishiranjansingh.url_shortener.persistence.UrlMapping;
import com.rishiranjansingh.url_shortener.persistence.UrlRepository;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
public class RedirectAndStatsIntegrationTest {
    @Autowired
    WebApplicationContext context;
    @Autowired
    UrlRepository repository;
    @Autowired
    Clock clock;
    @Autowired
    ObjectMapper objectMapper;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
        repository.deleteAll();
    }

    private void seed(String code, String url, Instant expiresAt) {
        repository.saveAndFlush(new UrlMapping(code, url, clock.instant(), expiresAt));
    }


    // Redirect Tests

    @Test
    void redirectsWith302LocationAndNoStore() throws Exception {
        seed("live001", "https://example.com/target?x=1&y=2", null);

        mockMvc.perform(get("/live001"))
            .andExpect(status().isFound())
            .andExpect(header().string("Location", "https://example.com/target?x=1&y=2"))
            .andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(content().string(""));
    }

    @Test
    void redirectsLinkWhoseExpiryIsInTheFuture() throws Exception {
        seed("future1", "https://example.com/soon", clock.instant().plus(1, ChronoUnit.HOURS));

        mockMvc.perform(get("/future1"))
            .andExpect(status().isFound())
            .andExpect(header().string("Location", "https://example.com/soon"));
    }

    @Test
    void unknownCodeReturns404InTheErrorShape() throws Exception {
        mockMvc.perform(get("/zzzzzzz"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.error").value("Not Found"))
            .andExpect(jsonPath("$.message").value("Short link not found"))
            .andExpect(jsonPath("$.path").value("/zzzzzzz"))
            .andExpect(header().doesNotExist("Location"));
    }

    @Test
    void expiredLinkReturns410WithoutLocation() throws Exception {
        seed("expire1", "https://example.com/old", clock.instant().minusSeconds(60));

        mockMvc.perform(get("/expire1"))
            .andExpect(status().isGone())
            .andExpect(jsonPath("$.status").value(410))
            .andExpect(jsonPath("$.error").value("Gone"))
            .andExpect(jsonPath("$.message").value("Short link has expired"))
            .andExpect(header().doesNotExist("Location"));
    }

    @Test
    void codesAreCaseSensitive() throws Exception {
        seed("AbCdEfG", "https://example.com/case", null);

        mockMvc.perform(get("/AbCdEfG")).andExpect(status().isFound());
        mockMvc.perform(get("/abcdefg")).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "abcdefgh", "ab_1234", "favicon.ico"})
    void malformedCodesReturn404(String code) throws Exception {
        mockMvc.perform(get("/" + code))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404));
    }

    // Stats Tests

    @Test
    void statsReturnMetadataForLinkWithoutExpiry() throws Exception {
        seed("stats01", "https://example.com/stats", null);

        mockMvc.perform(get("/api/urls/stats01/stats"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.shortCode").value("stats01"))
            .andExpect(jsonPath("$.originalUrl").value("https://example.com/stats"))
            .andExpect(jsonPath("$.createdAt").exists())
            .andExpect(jsonPath("$.expiresAt").isEmpty())
            .andExpect(jsonPath("$.clickCount").value(0));
    }

    @Test
    void statsAreStillAvailableForExpiredLinks() throws Exception {
        seed("pastexp", "https://example.com/gone", clock.instant().minusSeconds(60));

        mockMvc.perform(get("/api/urls/pastexp/stats"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.shortCode").value("pastexp"))
            .andExpect(jsonPath("$.expiresAt").exists());
    }

    @Test
    void statsForUnknownCodeReturn404() throws Exception {
        mockMvc.perform(get("/api/urls/zzzzzzz/stats"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Short link not found"));
    }

    @Test
    void statsForMalformedCodeReturn404() throws Exception {
        mockMvc.perform(get("/api/urls/abc/stats"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404));
    }

    // Combined Test

    @Test
    void createThenRedirectThenStats() throws Exception {
        String target = "https://example.com/full/flow?a=1&b=2";

        MvcResult result = mockMvc.perform(post("/api/urls")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"originalUrl\":\"" + target + "\"}"))
            .andExpect(status().isCreated())
            .andReturn();

        String body = result.getResponse().getContentAsString();
        String code = JsonPath.read(body, "$.shortCode");
        assertThat(code).matches("[0-9A-Za-z]{7}");

        mockMvc.perform(get("/" + code))
            .andExpect(status().isFound())
            .andExpect(header().string("Location", target));

        mockMvc.perform(get("/api/urls/" + code + "/stats"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.shortCode").value(code))
            .andExpect(jsonPath("$.originalUrl").value(target))
            .andExpect(jsonPath("$.clickCount").value(0));
    }
}

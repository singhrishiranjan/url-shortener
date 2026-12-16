package com.rishiranjansingh.url_shortener.api;

import com.rishiranjansingh.url_shortener.config.AppProperties;
import com.rishiranjansingh.url_shortener.persistence.UrlMapping;
import com.rishiranjansingh.url_shortener.service.UrlService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

class UrlControllerTest {

    @Test
    void createsUrlAtPathWithoutTrailingSlash() throws Exception {
        UrlService urlService = mock(UrlService.class);
        when(urlService.create("https://example.com/hello", null))
            .thenReturn(new UrlMapping(
                "abc1234",
                "https://example.com/hello",
                Instant.parse("2026-12-15T20:00:00Z"),
                null));
        MockMvc mockMvc = standaloneSetup(
            new UrlController(urlService, new AppProperties("http://localhost:8080"))
        ).build();

        mockMvc.perform(post("/api/urls")
                .contentType(APPLICATION_JSON)
                .content("""
                    {"originalUrl":"https://example.com/hello"}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.shortCode").value("abc1234"))
            .andExpect(jsonPath("$.originalUrl").value("https://example.com/hello"));
    }
}

package com.rishiranjansingh.url_shortener.api;

import com.rishiranjansingh.url_shortener.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class OpenApiIntegrationTest extends AbstractIntegrationTest {
    @Test
    void apiDocsDescribeTheMainEndpoints() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.info.title").value("URL Shortener API"))
            .andExpect(jsonPath("$.paths['/api/urls'].post").exists())
            .andExpect(jsonPath("$.paths['/api/urls/{code}/stats'].get").exists());
    }
}

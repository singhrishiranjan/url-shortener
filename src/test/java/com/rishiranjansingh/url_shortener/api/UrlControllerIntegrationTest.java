package com.rishiranjansingh.url_shortener.api;

import com.rishiranjansingh.url_shortener.TestcontainersConfiguration;
import com.rishiranjansingh.url_shortener.persistence.UrlMapping;
import com.rishiranjansingh.url_shortener.persistence.UrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;

import static org.assertj.core.api.AssertionsForInterfaceTypes.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
public class UrlControllerIntegrationTest {

    @Autowired
    WebApplicationContext context;

    @Autowired
    UrlRepository repository;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
        repository.deleteAll();
    }

    @Test
    void createReturns201WithCodeLocationAndPersistsRow() throws Exception {

        MvcResult result = mockMvc.perform(post("/api/urls")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                                { "originalUrl": "https://example.com/some/long/path" }
                                """))
            .andExpect(status().isCreated())
            .andExpect(header().exists("Location"))
            .andExpect(jsonPath("$.shortCode").isString())
            .andExpect(jsonPath("$.originalUrl").value("https://example.com/some/long/path"))
            .andReturn();

        List<UrlMapping> rows = repository.findAll();
        assertThat(rows).hasSize(1);
        String code = rows.getFirst().getShortCode();

        assertThat(code).matches("[0-9A-Za-z]{7}");
        assertThat(result.getResponse().getHeader("Location")).isEqualTo("/api/urls/" + code + "/stats");
        assertThat(result.getResponse().getContentAsString())
            .contains("\"shortUrl\":\"http://localhost:8080/" + code + "\"");
    }

    @Test
    void blankOriginalUrlIsRejectedWith400() throws Exception {
        mockMvc.perform(post("/api/urls")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{ \"originalUrl\": \"\" }"))
            .andExpect(status().isBadRequest());

        assertThat(repository.count()).isZero();
    }

    @Test
    void missingOriginalUrlIsRejectedWith400() throws Exception {
        mockMvc.perform(post("/api/urls")
            .contentType(MediaType.APPLICATION_JSON)).andExpect(
                status().isBadRequest()
        );
        assertThat(repository.count()).isZero();
    }
}

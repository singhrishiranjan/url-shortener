package com.rishiranjansingh.url_shortener.cache;

import com.rishiranjansingh.url_shortener.PostgresOnlyTestcontainersConfiguration;
import com.rishiranjansingh.url_shortener.persistence.UrlMapping;
import com.rishiranjansingh.url_shortener.persistence.UrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Clock;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
    "spring.data.redis.host=localhost",
    "spring.data.redis.port=1",
    "spring.data.redis.timeout=500ms",
    "spring.data.redis.connect-timeout=500ms"
})
@Import(PostgresOnlyTestcontainersConfiguration.class)
class RedisUnavailableIntegrationTest {

    @Autowired
    WebApplicationContext context;
    @Autowired
    UrlRepository repository;
    @Autowired
    Clock clock;

    MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
        repository.deleteAll();
    }

    @Test
    void redirectsStillWorkWithoutRedis() throws Exception {
        repository.saveAndFlush(new UrlMapping("live001", "https://example.com/target", clock.instant(), null));

        mockMvc.perform(get("/live001"))
            .andExpect(status().isFound())
            .andExpect(header().string("Location", "https://example.com/target"));
    }

    @Test
    void creatingLinksStillWorksWithoutRedis() throws Exception {
        mockMvc.perform(post("/api/urls")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"originalUrl\":\"https://example.com/page\"}"))
            .andExpect(status().isCreated());
    }
}

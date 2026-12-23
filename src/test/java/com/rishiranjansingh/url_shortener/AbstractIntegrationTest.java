package com.rishiranjansingh.url_shortener;

import com.rishiranjansingh.url_shortener.persistence.UrlMapping;
import com.rishiranjansingh.url_shortener.persistence.UrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Clock;
import java.time.Instant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
public class AbstractIntegrationTest {
    @Autowired
    protected WebApplicationContext webApplicationContext;
    @Autowired
    protected UrlRepository repository;
    @Autowired
    protected Clock clock;

    @Autowired
    protected StringRedisTemplate redis;

    protected MockMvc mockMvc;

    @BeforeEach
    void resetDatabaseAndBuildMockMvc() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build();
        repository.deleteAll();
        redis.execute((RedisCallback<Void>) connection -> {
            connection.serverCommands().flushAll();
            return null;
        });
    }

    protected UrlMapping seed(String code, String url, Instant expiresAt) {
        return repository.saveAndFlush(new UrlMapping(code, url, clock.instant(), expiresAt));
    }

    protected ResultActions postJson(String json) throws Exception {
        return mockMvc.perform(post("/api/urls")
            .contentType(MediaType.APPLICATION_JSON)
            .content(json));
    }
}

package com.rishiranjansingh.url_shortener.api;

import com.rishiranjansingh.url_shortener.TestcontainersConfiguration;
import com.rishiranjansingh.url_shortener.persistence.UrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
public class UrlValidationIntegrationTest {
    private static final String PREFIX = "https://example.com/";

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

    private ResultActions postJson(String json) throws Exception {
        return mockMvc.perform(
            post("/api/urls")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json)
        );
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
        javascript:alert(1)             | must use http or https
        ftp://example.com/file          | must use http or https
        https://user:pw@example.com     | must not contain credentials
        http://localhost:8080/abc1234   | must not point to this service
        """)
    void rejectsBadUrlsWithFieldError(
        String url,
        String expectedMessage
    ) throws Exception {
        postJson("{\"originalUrl\":\"" + url + "\"}")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.error").value("Bad Request"))
            .andExpect(jsonPath("$.message").value("Validation failed"))
            .andExpect(jsonPath("$.path").value("/api/urls"))
            .andExpect(jsonPath("$.timestamp").exists())
            .andExpect(jsonPath("$.fieldErrors.length()").value(1))
            .andExpect(jsonPath("$.fieldErrors[0].field").value("originalUrl"))
            .andExpect(jsonPath("$.fieldErrors[0].message").value(expectedMessage));

        assertThat(repository.count()).isZero();
    }

    @Test
    void blankUrlReportsTheFieldOnce() throws Exception {
        postJson("{\"originalUrl\":\"\"}")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.length()").value(1))
            .andExpect(jsonPath("$.fieldErrors[0].field").value("originalUrl"));
    }

    @Test
    void rejectsUrlLongerThan2048Characters() throws Exception {
        String tooLong = PREFIX + "a".repeat(2049 - PREFIX.length());

        postJson("{\"originalUrl\":\"" + tooLong + "\"}")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.length()").value(1))
            .andExpect(jsonPath("$.fieldErrors[0].message").value("must be at most 2048 characters"));
    }

    @Test
    void acceptsUrlOfExactly2048Characters() throws Exception {
        String maxLength = PREFIX + "a".repeat(2048 - PREFIX.length());

        postJson("{\"originalUrl\":\"" + maxLength + "\"}")
            .andExpect(status().isCreated());
    }

    @Test
    void rejectsExpiryInThePast() throws Exception {
        postJson("{\"originalUrl\":\"https://example.com\",\"expiresAt\":\"2000-01-01T00:00:00Z\"}")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors[0].field").value("expiresAt"))
            .andExpect(jsonPath("$.fieldErrors[0].message").value("must be in the future"));

        assertThat(repository.count()).isZero();
    }
    @Test
    void acceptsExpiryInTheFuture() throws Exception {
        String expiry = Instant.now().plus(1, ChronoUnit.DAYS).toString();

        postJson("{\"originalUrl\":\"https://example.com\",\"expiresAt\":\"" + expiry + "\"}")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.expiresAt").exists());
    }

    @Test
    void reportsAllInvalidFieldsTogether() throws Exception {
        postJson("{\"originalUrl\":\"ftp://example.com\",\"expiresAt\":\"2000-01-01T00:00:00Z\"}")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.length()").value(2));
    }

    @Test
    void malformedJsonReturnsConsistentErrorWithoutFieldErrors() throws Exception {
        postJson("{ not json")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.path").value("/api/urls"))
            .andExpect(jsonPath("$.fieldErrors").doesNotExist());
    }

    @Test
    void wrongContentTypeReturns415InTheSameShape() throws Exception {
        mockMvc.perform(post("/api/urls").contentType(MediaType.TEXT_PLAIN).content("hello"))
            .andExpect(status().isUnsupportedMediaType())
            .andExpect(jsonPath("$.status").value(415))
            .andExpect(jsonPath("$.error").value("Unsupported Media Type"));
    }

    @Test
    void wrongMethodReturns405InTheSameShape() throws Exception {
        mockMvc.perform(get("/api/urls"))
            .andExpect(status().isMethodNotAllowed())
            .andExpect(jsonPath("$.status").value(405))
            .andExpect(jsonPath("$.path").value("/api/urls"));
    }

    @Test
    void unknownPathReturns404InTheSameShape() throws Exception {
        mockMvc.perform(get("/api/does-not-exist"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(jsonPath("$.path").value("/api/does-not-exist"));
    }
}

package com.rishiranjansingh.url_shortener.persistence;


import com.rishiranjansingh.url_shortener.AbstractIntegrationTest;
import com.rishiranjansingh.url_shortener.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
public class UrlRepositoryIntegrationTest extends AbstractIntegrationTest {
    @Autowired
    JdbcTemplate jdbcTemplate;

    @Test
    void flywayCreatedTheUrlsTable() {
        Integer count = jdbcTemplate.queryForObject(
            "select count(*) from information_schema.tables where table_name = 'urls'",
            Integer.class);
        assert Objects.equals(count, 1);
    }

    @Test
    void savesAndFindsByShortCode() {
        repository.save(
            new UrlMapping(
                "abc1234",
                "https://example.com",
                clock.instant(),
                null

            )
        );

        var found = repository.findByShortCode("abc1234");

        assertThat(found).isPresent();
        assertThat(found.get().getOriginalUrl())
            .isEqualTo("https://example.com");
        assertThat(found.get().getClickCount()).isZero();
    }

    @Test
    void duplicateShortCodeViolatesUniqueConstraint() {
        repository.saveAndFlush(new UrlMapping("dup1234", "https://a.example", clock.instant(), null));

        assertThatThrownBy(() -> repository.saveAndFlush(
            new UrlMapping("dup1234", "https://b.example", clock.instant(), null)))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void incrementClickCountAddsOnePerCallAndReportsRowsChanged() {
        seed("abc1234", "https://example.com", null);

        assertThat(repository.incrementClickCount("abc1234")).isEqualTo(1);
        assertThat(repository.incrementClickCount("abc1234")).isEqualTo(1);
        assertThat(repository.incrementClickCount("zzzzzzz")).isZero();

        assertThat(repository.findByShortCode("abc1234").orElseThrow().getClickCount()).isEqualTo(2);
    }

    @Test
    void concurrentIncrementsNeverLoseUpdates() throws Exception {
        seed("abc1234", "https://example.com", null);
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Future<Integer>> futures = new ArrayList<>();
            for (int i = 0; i < 200; i++) {
                futures.add(pool.submit(() -> repository.incrementClickCount("abc1234")));
            }
            for (Future<Integer> future : futures) {
                assertThat(future.get(30, TimeUnit.SECONDS)).isEqualTo(1);
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(repository.findByShortCode("abc1234").orElseThrow().getClickCount()).isEqualTo(200);
    }
}

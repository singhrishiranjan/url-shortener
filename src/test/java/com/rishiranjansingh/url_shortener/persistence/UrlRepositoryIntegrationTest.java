package com.rishiranjansingh.url_shortener.persistence;


import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import com.rishiranjansingh.url_shortener.TestcontainersConfiguration;


import java.time.Clock;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
public class UrlRepositoryIntegrationTest {

    @Autowired
    UrlRepository repository;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    Clock clock;

    @BeforeEach
    void cleanTable() {
        repository.deleteAll();
    }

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
        repository.saveAndFlush(new UrlMapping("dup1234", "https://a.example", clock.instant(), null ));

        assertThatThrownBy(() -> repository.saveAndFlush(
            new UrlMapping("dup1234", "https://b.example", clock.instant(), null)))
            .isInstanceOf(DataIntegrityViolationException.class);
    }
}

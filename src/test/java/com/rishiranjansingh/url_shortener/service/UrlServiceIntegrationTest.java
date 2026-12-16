package com.rishiranjansingh.url_shortener.service;

import com.rishiranjansingh.url_shortener.TestcontainersConfiguration;
import com.rishiranjansingh.url_shortener.persistence.UrlMapping;
import com.rishiranjansingh.url_shortener.persistence.UrlRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import java.time.Clock;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.Mockito.*;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
public class UrlServiceIntegrationTest {

    @Autowired UrlService urlService;
    @Autowired UrlRepository repository;
    @Autowired Clock clock;

    @BeforeEach
    public void cleanTable() {
        repository.deleteAll();
    }

    @Test
    void createsCodeWithSevenCharactterCodes() {
        UrlMapping created = urlService.create("https://example.com/page", null);

        assertThat(created.getId()).isNotNull();
        assertThat(created.getShortCode()).matches("[0-9A-Za-z]{7}");
        assertThat(repository.findByShortCode(created.getShortCode())).isPresent();
    }

    @Test
    void retriesWhenGeneratedCodeAlreadyExistsInRealDatabase() {
        repository.saveAndFlush(new UrlMapping("taken01", "https://existing.example", clock.instant(), null));
        ShortCodeGenerator generator = mock(ShortCodeGenerator.class);
        when(generator.generate()).thenReturn("taken01", "fresh02");
        UrlService service = new UrlService(repository, generator, clock);

        UrlMapping created = service.create("https://new.example", null);

        assertThat(created.getShortCode()).isEqualTo("fresh02");
        assertThat(repository.count()).isEqualTo(2);
        verify(generator, times(2)).generate();
    }
}

package com.rishiranjansingh.url_shortener.service;


import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.random.RandomGenerator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

public class ShortCodeGeneratorTest {

    @Test
    void alwaysGeneratesSevenAlphanumericCharacters() {
        ShortCodeGenerator generator = new ShortCodeGenerator(new Random(7));
        for (int i = 0; i < 10_000; i++) {
            assertThat(generator.generate()).matches("[0-9a-zA-Z]{7}");
        }
    }

    @Test
    void lowestAndHighestPossibleValuesGiveSevenCharacters() {
        RandomGenerator random = mock(RandomGenerator.class);
        ShortCodeGenerator generator = new ShortCodeGenerator(random);

        when(random.nextLong(ShortCodeGenerator.MIN_VALUE, ShortCodeGenerator.MAX_VALUE_EXCLUSIVE))
            .thenReturn(ShortCodeGenerator.MIN_VALUE, ShortCodeGenerator.MAX_VALUE_EXCLUSIVE - 1);

        assertThat(generator.generate()).isEqualTo("1000000");
        assertThat(generator.generate()).isEqualTo("ZZZZZZZ");
        verify(random, org.mockito.Mockito.times(2))
            .nextLong(ShortCodeGenerator.MIN_VALUE, ShortCodeGenerator.MAX_VALUE_EXCLUSIVE);
    }
}

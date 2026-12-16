package com.rishiranjansingh.url_shortener.service;

import jakarta.validation.constraints.Null;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Random;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;


public class Base62Test {

    @ParameterizedTest
    @CsvSource({
        "0,0",
        "10,a",
        "17,h",
        "35,z",
        "36,A",
        "61,Z",
        "62,10",
        "3843,ZZ",
        "3844,100"
    })
    void encodesKnownValues(long value, String code) {
        assertThat(Base62.encode(value)).isEqualTo(code);
    }

    @Test
    void roundTripsRandomValues() {
        Random random = new Random(42);

        long min = 1;
        long max = 1;

        for (int i = 0; i < 6; i++) min *= 62;
        max = min * 62;

        for (int i = 0; i < 10_000; i++) {
            long value = random.nextLong(min, max);

            assertThat(Base62.decode(Base62.encode(value)))
                .isEqualTo(value);
        }
    }

    @Test
    void encodeRejectsNegativeValues() {
        assertThatThrownBy(() -> Base62.encode(-1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void decodeRejectsInvalidInput() {
        assertThatThrownBy(() -> Base62.decode("ab-c")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Base62.decode("")).isInstanceOf(IllegalArgumentException.class);
    }

}

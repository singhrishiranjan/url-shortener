package com.rishiranjansingh.url_shortener.service;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

class ShortCodeTest {
    @ParameterizedTest
    @ValueSource(strings = {"abc1234", "ABCDEFG", "0000000", "zZ9aA8b"})
    void acceptsSevenAlphanumericCharacters(String code) {
        assertThat(ShortCode.isValid(code)).isTrue();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"abc123", "abc12345", "abc-123", "abc 123", "ábc1234", "abc1234\n"})
    void rejectsEverythingElse(String code) {
        assertThat(ShortCode.isValid(code)).isFalse();
    }

}

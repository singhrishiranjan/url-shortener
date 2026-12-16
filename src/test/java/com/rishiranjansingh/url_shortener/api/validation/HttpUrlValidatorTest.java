package com.rishiranjansingh.url_shortener.api.validation;

import com.rishiranjansingh.url_shortener.config.AppProperties;
import jakarta.validation.ConstraintValidatorContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class HttpUrlValidatorTest {
    private final HttpUrlValidator validator =
        new HttpUrlValidator(new AppProperties("http://localhost:8080"));

    private final ConstraintValidatorContext context =
        mock(ConstraintValidatorContext.class, RETURNS_DEEP_STUBS);

    @ParameterizedTest
    @ValueSource(strings = {
        "https://example.com",
        "http://example.com/path?x=1&y=2#section",
        "HTTPS://EXAMPLE.COM/Some/Path",
        "https://example.com:8443/secure",
        "http://localhost:3000/dev-frontend",
        "http://localhost/port-80-is-not-8080",
        "http://127.0.0.1:9000/health"
    })
    void acceptsValidUrls(String url) {
        assertThat(validator.isValid(url, context)).isTrue();
        verifyNoInteractions(context);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void leavesNullAndBlankToNotBlank(String value) {
        assertThat(validator.isValid(value, context)).isTrue();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
        javascript:alert(1)                  | must use http or https
        ftp://example.com/file               | must use http or https
        mailto:someone@example.com           | must use http or https
        data:text/plain;base64,SGVsbG8=      | must use http or https
        //example.com/path                   | must use http or https
        http:/no-host                        | must include a host
        https://user:pass@example.com/       | must not contain credentials
        http://localhost:8080/abc1234        | must not point to this service
        http://LOCALHOST:8080                | must not point to this service
        http://exa mple.com                  | must be a well-formed URL (percent-encode special characters)
        """)
    void rejectsInvalidUrlsWithSpecificMessage(String url, String expectedMessage) {
        assertThat(validator.isValid(url, context)).isFalse();
        verify(context).disableDefaultConstraintViolation();
        verify(context).buildConstraintViolationWithTemplate(expectedMessage);
    }

    @Test
    void treatsDefaultPortsAsEqualWhenCheckingOwnHost() {
        HttpUrlValidator httpsValidator = new HttpUrlValidator(new AppProperties("https://sho.rt"));

        assertThat(httpsValidator.isValid("https://sho.rt:443/abc", context)).isFalse();
        assertThat(httpsValidator.isValid("https://SHO.RT/abc", context)).isFalse();
    }
}

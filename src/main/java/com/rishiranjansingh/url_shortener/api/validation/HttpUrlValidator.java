package com.rishiranjansingh.url_shortener.api.validation;

import com.rishiranjansingh.url_shortener.config.AppProperties;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.net.URI;
import java.net.URISyntaxException;

//this validator handles @ValidHttpUrl when applied to a String.
public class HttpUrlValidator implements ConstraintValidator<ValidHttpUrl, String> {
    private final URI self;

    public HttpUrlValidator(AppProperties properties) {
        this.self = URI.create(properties.baseUrl());
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {

        if (value == null || value.isBlank()) {
            return true;
        }

        URI uri;

        try {
            uri = new URI(value);
        } catch (URISyntaxException e) {
            return fail(
                context,
                "must be a well-formed URL (percent-encode special characters)"
            );
        }

        String scheme = uri.getScheme();

        if (scheme == null ||
            !(scheme.equalsIgnoreCase("http") ||
                scheme.equalsIgnoreCase("https"))) {

            return fail(context, "must use http or https");
        }

        if (uri.getRawUserInfo() != null) {
            return fail(context, "must not contain credentials");
        }

        if (uri.getHost() == null || uri.getHost().isBlank()) {
            return fail(context, "must include a host");
        }

        if (uri.getHost().equalsIgnoreCase(self.getHost())
            && effectivePort(uri) == effectivePort(self)) {
            return fail(context, "must not point to this service");
        }
        return true;


    }


    private static int effectivePort(URI uri) {
        if (uri.getPort() != -1) {
            return uri.getPort();
        }
        return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
    }

    private static boolean fail(ConstraintValidatorContext context, String message) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message).addConstraintViolation();
        return false;
    }
}

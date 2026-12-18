package com.rishiranjansingh.url_shortener.service;

import java.util.regex.Pattern;

public final class ShortCode {
    public static final int LENGTH = 7;
    public static final Pattern VALID = Pattern.compile("[0-9a-zA-Z]{" + LENGTH + "}");

    private ShortCode() {

    }

    public static boolean isValid(String code) {
        return code != null && VALID.matcher(code).matches();
    }
}

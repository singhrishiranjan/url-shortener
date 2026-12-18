package com.rishiranjansingh.url_shortener.service;

public final class Base62 {

    private static final String ALPHABET =
        "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ";

    private static final Integer BASE = ALPHABET.length();

    public static String encode(long value) {
        if (value < 0) {
            throw new IllegalArgumentException("value must be non-negative: " + value);
        }
        if (value == 0) {
            return String.valueOf(ALPHABET.charAt(0));
        }
        StringBuilder sb = new StringBuilder();
        while (value > 0) {
            sb.append(ALPHABET.charAt((int) (value % BASE)));
            value /= BASE;
        }
        return sb.reverse().toString();
    }

    public static long decode(String value) {
        if (value == null || value.isEmpty()) {
            throw new IllegalArgumentException("encoded value cannot be empty");
        }
        long result = 0;
        for (int i = 0; i < value.length(); i++) {
            int digit = ALPHABET.indexOf(value.charAt(i));

            if (digit == -1) {
                throw new IllegalArgumentException("illegal Base62 character: " + value.charAt(i));
            }
            result = result * BASE + digit;
        }
        return result;
    }


}


package com.rishiranjansingh.url_shortener.service;

import org.springframework.stereotype.Component;

import java.util.random.RandomGenerator;

@Component
public class ShortCodeGenerator {

    //62^6: the smallest value that encodes to 7 characters ("1000000").
    static final long MIN_VALUE = 56_800_235_584L;

    //62^7: the first value that would need 8 characters (exclusive upper bound).
    static final long MAX_VALUE_EXCLUSIVE = 3_521_614_606_208L;

    private final RandomGenerator random;

    public ShortCodeGenerator(RandomGenerator random) {
        this.random = random;
    }

    public String generate() {
        return Base62.encode(random.nextLong(MIN_VALUE, MAX_VALUE_EXCLUSIVE));
    }
}

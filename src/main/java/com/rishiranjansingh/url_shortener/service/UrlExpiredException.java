package com.rishiranjansingh.url_shortener.service;

public class UrlExpiredException extends RuntimeException {
    public UrlExpiredException() {
        super("Short link has expired");
    }
}

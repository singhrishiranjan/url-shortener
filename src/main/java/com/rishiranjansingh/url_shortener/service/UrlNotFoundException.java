package com.rishiranjansingh.url_shortener.service;

public class UrlNotFoundException extends RuntimeException {
    public UrlNotFoundException() {
        super("Short link not found");
    }
}

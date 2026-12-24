package com.rishiranjansingh.url_shortener.config;


import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    public OpenAPI urlShortenerOpenApi() {
        return new OpenAPI().info(new Info()
            .title("URL Shortener API")
            .version("1.0.0")
            .description("Create short links, redirect with Redis-cached lookups, and read click statistics."));
    }
}

package com.rishiranjansingh.url_shortener.api;

import com.rishiranjansingh.url_shortener.config.AppProperties;
import com.rishiranjansingh.url_shortener.persistence.UrlMapping;
import com.rishiranjansingh.url_shortener.service.UrlService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@Tag(name = "Short links", description = "Create short links and read their statistics")
@RestController
@RequestMapping("/api/urls")
public class UrlController {
    private final UrlService urlService;
    private final AppProperties properties;

    public UrlController(UrlService urlService, AppProperties properties) {
        this.urlService = urlService;
        this.properties = properties;
    }

    @Operation(summary = "Create a short link",
        description = "Generates a random 7-character code. An optional expiry makes the link return 410 afterwards.")
    @ApiResponses({
        @ApiResponse(responseCode = "201", description = "Link created"),
        @ApiResponse(responseCode = "400", description = "Validation failed",
            content = @Content(schema = @Schema(implementation = ApiError.class))),
        @ApiResponse(responseCode = "429", description = "Rate limit exceeded (see the Retry-After header)",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @PostMapping
    public ResponseEntity<CreateUrlResponse> create(@Valid @RequestBody CreateUrlRequest request) {
        UrlMapping created = urlService.create(
            request.originalUrl(),
            request.expiresAt()
        );
        URI location = URI.create("/api/urls/" + created.getShortCode() + "/stats");

        return ResponseEntity.created(location)
            .body(CreateUrlResponse.from(created, properties.baseUrl()));
    }

    @Operation(summary = "Get link statistics",
        description = "Works for expired links too. clickCount is eventually consistent (counting is asynchronous).")
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "Statistics"),
        @ApiResponse(responseCode = "404", description = "Unknown or malformed code",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/{code}/stats")
    public StatsResponse stats(@PathVariable("code") String code) {
        return StatsResponse.from(urlService.getStats(code));
    }
}

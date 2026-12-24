package com.rishiranjansingh.url_shortener.api;

import com.rishiranjansingh.url_shortener.analytics.ClickRecorder;
import com.rishiranjansingh.url_shortener.service.UrlService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@Tag(name = "Redirect")
@RestController
public class RedirectController {
    private final UrlService urlService;
    private final ClickRecorder clickRecorder;

    public RedirectController(UrlService urlService, ClickRecorder clickRecorder) {

        this.urlService = urlService;
        this.clickRecorder = clickRecorder;
    }

    @Operation(summary = "Redirect to the original URL",
        description = "Responds 302 and records a click. Open it in the browser address bar or with curl: "
            + "Swagger's Try-it-out cannot show a cross-site redirect.")
    @ApiResponses({
        @ApiResponse(responseCode = "302", description = "Redirect",
            headers = @Header(name = "Location", description = "The original URL")),
        @ApiResponse(responseCode = "404", description = "Unknown or malformed code",
            content = @Content(schema = @Schema(implementation = ApiError.class))),
        @ApiResponse(responseCode = "410", description = "The link has expired",
            content = @Content(schema = @Schema(implementation = ApiError.class))),
        @ApiResponse(responseCode = "429", description = "Rate limit exceeded",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    })
    @GetMapping("/{code:[0-9a-zA-Z]+}")
    public ResponseEntity<Void> redirect(@PathVariable("code") String code, HttpServletRequest request) {
        String target = urlService.resolveOriginalUrl(code);

        if (!HttpMethod.HEAD.matches(request.getMethod())) {
            clickRecorder.recordClick(code);
        }

        return ResponseEntity.status(HttpStatus.FOUND)
            .location(URI.create(target))
            .cacheControl(CacheControl.noStore())
            .build();
    }
}

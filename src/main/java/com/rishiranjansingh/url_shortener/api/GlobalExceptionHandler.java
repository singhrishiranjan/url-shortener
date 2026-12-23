package com.rishiranjansingh.url_shortener.api;

import com.rishiranjansingh.url_shortener.ratelimit.RateLimitExceededException;
import com.rishiranjansingh.url_shortener.service.ShortCodeGenerationException;
import com.rishiranjansingh.url_shortener.service.UrlExpiredException;
import com.rishiranjansingh.url_shortener.service.UrlNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class.getName());

    private final Clock clock;

    public GlobalExceptionHandler(Clock clock) {
        this.clock = clock;
    }

    // 400: @Valid failed on the request body
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
        MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request
    ) {
        List<ApiError.FieldError> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
            .map(fe -> new ApiError.FieldError(fe.getField(), fe.getDefaultMessage()))
            .sorted(Comparator.comparing(ApiError.FieldError::field).thenComparing(ApiError.FieldError::message))
            .toList();
        return respond(status, headers, "Validation failed", request, fieldErrors);
    }

    // 400: malformed JSON, missing body, or a value of the wrong type (e.g. a bad date)
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
        HttpMessageNotReadableException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        return respond(status, headers,
            "Request body is missing, malformed, or has a value of the wrong type "
                + "(dates must be ISO-8601, e.g. 2027-01-31T10:00:00Z)",
            request, null);
    }

    // Everything else Spring handles itself (404, 405, 415, ...): same shape, Spring's own safe message
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
        Exception ex, Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        String message = (body instanceof ProblemDetail problem && problem.getDetail() != null)
            ? problem.getDetail()
            : reason(statusCode);
        return respond(statusCode, headers, message, request, null);
    }

    // 500: all retries collided. Log the details, tell the client only what it needs.
    @ExceptionHandler(ShortCodeGenerationException.class)
    public ResponseEntity<Object> handleShortCodeGeneration(ShortCodeGenerationException ex, WebRequest request) {
        log.error("Short code generation failed", ex);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, new HttpHeaders(),
            "Could not create a short link right now. Please try again.", request, null);
    }


    // 500: rest
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
        log.error("Unexpected error", ex);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, new HttpHeaders(),
            "An unexpected error occurred.", request, null);
    }

    // 404: unknown or malformed short code
    @ExceptionHandler(UrlNotFoundException.class)
    public ResponseEntity<Object> handleUrlNotFound(UrlNotFoundException ex, WebRequest request) {
        return respond(HttpStatus.NOT_FOUND, new HttpHeaders(), "Short link not found", request, null);
    }

    // 410: the link existed but has expired. 410 ("gone, and not coming back") is more precise than 404.
    @ExceptionHandler(UrlExpiredException.class)
    public ResponseEntity<Object> handleUrlExpired(UrlExpiredException ex, WebRequest request) {
        return respond(HttpStatus.GONE, new HttpHeaders(), "Short link has expired", request, null);
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<Object> handleRateLimitExceeded(RateLimitExceededException ex, WebRequest request) {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()));
        return respond(HttpStatus.TOO_MANY_REQUESTS, headers, "Too many requests. Please retry later.", request, null);
    }


    private ResponseEntity<Object> respond(
        HttpStatusCode status, HttpHeaders headers, String message, WebRequest request,
        List<ApiError.FieldError> fieldErrors) {
        ApiError body = new ApiError(
            clock.instant(), status.value(), reason(status), message, path(request), fieldErrors);
        return new ResponseEntity<>(body, headers, status);
    }

    private static String reason(HttpStatusCode status) {
        HttpStatus resolved = HttpStatus.resolve(status.value());
        return resolved != null ? resolved.getReasonPhrase() : "Error";
    }

    private static String path(WebRequest request) {
        return request instanceof ServletWebRequest servletRequest
            ? servletRequest.getRequest().getRequestURI()
            : "";
    }
}

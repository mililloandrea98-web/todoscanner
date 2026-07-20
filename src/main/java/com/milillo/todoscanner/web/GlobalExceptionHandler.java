package com.milillo.todoscanner.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.io.UncheckedIOException;
import java.util.Map;

/**
 * Translates service-layer validation errors into clean HTTP error responses.
 * <p>
 * Applies across all {@code @RestController} beans in the application (currently only
 * {@link com.milillo.todoscanner.web.TodoScanController}), so new controllers get the
 * same error translation for free without repeating {@code try/catch} boilerplate.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Handles {@link IllegalArgumentException} thrown anywhere in the request-handling
     * pipeline (typically from {@link com.milillo.todoscanner.service.TodoScannerService#scan}
     * when the given path isn't a directory), converting it into a client error response
     * instead of the default {@code 500 Internal Server Error}.
     *
     * @param e the exception thrown by application code; its {@link Throwable#getMessage()}
     *          is surfaced verbatim to the client
     * @return a {@code 400 Bad Request} with a {@code {"error": message}} JSON body
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleIllegalArgument(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
    }

    /**
     * Handles {@link UncheckedIOException} thrown when the directory tree can't be walked
     * (e.g. a permissions error, or a file/directory removed concurrently mid-scan), converting
     * it into a client-safe error response instead of Spring's default {@code 500} error page.
     *
     * @param e the exception thrown while walking the filesystem; its {@link Throwable#getMessage()}
     *          is surfaced verbatim to the client
     * @return a {@code 500 Internal Server Error} with a {@code {"error": message}} JSON body
     */
    @ExceptionHandler(UncheckedIOException.class)
    public ResponseEntity<Map<String, String>> handleUncheckedIO(UncheckedIOException e) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", e.getMessage()));
    }
}

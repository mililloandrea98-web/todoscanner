package com.milillo.todoscanner.web;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void mapsIllegalArgumentExceptionToBadRequestWithErrorBody() {
        ResponseEntity<Map<String, String>> response =
                handler.handleIllegalArgument(new IllegalArgumentException("Not a directory: /tmp/file.txt"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).containsExactly(Map.entry("error", "Not a directory: /tmp/file.txt"));
    }

    @Test
    void mapsUncheckedIOExceptionToInternalServerErrorWithErrorBody() {
        UncheckedIOException exception =
                new UncheckedIOException("Failed to walk directory: /tmp/repo", new IOException("permission denied"));

        ResponseEntity<Map<String, String>> response = handler.handleUncheckedIO(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).containsExactly(Map.entry("error", "Failed to walk directory: /tmp/repo"));
    }
}

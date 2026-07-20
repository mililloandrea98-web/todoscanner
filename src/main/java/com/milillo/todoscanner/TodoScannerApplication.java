package com.milillo.todoscanner;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point for the todo-scanner Spring Boot application.
 * <p>
 * This is a single-purpose web service: given a filesystem path, it recursively scans
 * for {@code TODO}/{@code FIXME} comments and exposes the results over a REST endpoint.
 * There is no persistence layer; every request triggers a fresh, synchronous filesystem walk.
 * <p>
 * See {@link com.milillo.todoscanner.web.TodoScanController} for the HTTP entry point and
 * {@link com.milillo.todoscanner.service.TodoScannerService} for the scanning logic.
 */
@SpringBootApplication
public class TodoScannerApplication {

    /**
     * Boots the embedded web server and starts listening for requests.
     *
     * @param args standard Java command-line arguments, forwarded to Spring Boot
     */
    public static void main(String[] args) {
        SpringApplication.run(TodoScannerApplication.class, args);
    }
}

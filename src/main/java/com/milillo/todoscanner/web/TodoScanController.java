package com.milillo.todoscanner.web;

import com.milillo.todoscanner.model.FileTodos;
import com.milillo.todoscanner.service.TodoScannerService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Path;
import java.util.List;

/**
 * Exposes the TODO/FIXME scanner over HTTP.
 * <p>
 * This is a thin adapter: it parses the incoming request and delegates all scanning
 * logic to {@link TodoScannerService}. There is a single endpoint, {@code GET /api/todos},
 * documented on {@link #scan(String)}. Validation errors raised by the service (e.g. a
 * non-directory path) are translated into {@code 400} responses by
 * {@link com.milillo.todoscanner.web.GlobalExceptionHandler}, so this controller has no
 * error-handling logic of its own.
 */
@RestController
public class TodoScanController {

    private final TodoScannerService todoScannerService;

    /**
     * Creates the controller with its scanning dependency.
     *
     * @param todoScannerService scanning service injected by Spring, used to fulfil requests
     */
    public TodoScanController(TodoScannerService todoScannerService) {
        this.todoScannerService = todoScannerService;
    }

    /**
     * Scans the directory at {@code path} for TODO/FIXME comments.
     * <p>
     * Example: {@code GET /api/todos?path=C:/projects/my-repo}.
     *
     * @param path absolute path of the directory to scan; must be an absolute filesystem path
     * @return matches grouped by file, sorted by relative path; a {@code 400} response with a
     *         JSON {@code {"error": ...}} body is returned instead if {@code path} is not
     *         absolute or does not point to a directory
     *         (see {@link com.milillo.todoscanner.web.GlobalExceptionHandler})
     */
    @GetMapping("/api/todos")
    public List<FileTodos> scan(@RequestParam String path) {
        Path resolved = Path.of(path);
        if (!resolved.isAbsolute()) {
            throw new IllegalArgumentException("Path must be absolute: " + path);
        }
        return todoScannerService.scan(resolved);
    }
}

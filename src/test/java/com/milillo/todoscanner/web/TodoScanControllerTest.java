package com.milillo.todoscanner.web;

import com.milillo.todoscanner.model.FileTodos;
import com.milillo.todoscanner.model.TodoItem;
import com.milillo.todoscanner.service.TodoScannerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Path;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web-layer tests for {@link TodoScanController}: verifies HTTP wiring using a mocked
 * {@link TodoScannerService}, without touching the real filesystem.
 */
@WebMvcTest(TodoScanController.class)
class TodoScanControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TodoScannerService todoScannerService;

    @Test
    void returnsScanResultsAsJson() throws Exception {
        List<FileTodos> mockResult = List.of(
                new FileTodos("A.java", List.of(new TodoItem("TODO", 2, "refactor this method"))));
        when(todoScannerService.scan(any(Path.class))).thenReturn(mockResult);

        mockMvc.perform(get("/api/todos").param("path", "C:/some/repo"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/json"))
                .andExpect(jsonPath("$[0].filePath").value("A.java"))
                .andExpect(jsonPath("$[0].items[0].tag").value("TODO"))
                .andExpect(jsonPath("$[0].items[0].lineNumber").value(2))
                .andExpect(jsonPath("$[0].items[0].text").value("refactor this method"));

        verify(todoScannerService).scan(Path.of("C:/some/repo"));
    }

    @Test
    void returnsEmptyArrayWhenNoMatchesFound() throws Exception {
        when(todoScannerService.scan(any(Path.class))).thenReturn(List.of());

        mockMvc.perform(get("/api/todos").param("path", "C:/some/repo"))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void returnsBadRequestWhenPathIsNotADirectory() throws Exception {
        when(todoScannerService.scan(any(Path.class)))
                .thenThrow(new IllegalArgumentException("Not a directory: C:/some/file.txt"));

        mockMvc.perform(get("/api/todos").param("path", "C:/some/file.txt"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Not a directory: C:/some/file.txt"));
    }

    @Test
    void returnsBadRequestWhenPathParamIsMissing() throws Exception {
        mockMvc.perform(get("/api/todos"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsBadRequestWhenPathIsNotAbsolute() throws Exception {
        mockMvc.perform(get("/api/todos").param("path", "relative/path"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Path must be absolute: relative/path"));
    }
}

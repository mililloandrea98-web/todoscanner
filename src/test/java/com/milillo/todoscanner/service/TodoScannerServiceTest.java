package com.milillo.todoscanner.service;

import com.milillo.todoscanner.model.FileTodos;
import com.milillo.todoscanner.model.TodoItem;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TodoScannerServiceTest {

    private final TodoScannerService service = new TodoScannerService();

    @TempDir
    Path tempDir;

    @BeforeEach
    void setUp() throws IOException {
        Files.writeString(tempDir.resolve("A.java"), """
                public class A {
                    // TODO: refactor this method
                    void foo() {}
                }
                """);

        Files.writeString(tempDir.resolve("B.java"), """
                public class B {
                    // FIXME broken on edge case
                    void bar() {}
                    // nothing to see here
                }
                """);

        Path ignoredDir = tempDir.resolve("node_modules");
        Files.createDirectories(ignoredDir);
        Files.writeString(ignoredDir.resolve("lib.js"), "// TODO should be ignored");
    }

    @Test
    void findsTodosAndFixmesGroupedByFileSortedAlphabetically() {
        List<FileTodos> result = service.scan(tempDir);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).filePath()).isEqualTo("A.java");
        assertThat(result.get(1).filePath()).isEqualTo("B.java");

        assertThat(result.get(0).items())
                .containsExactly(new TodoItem("TODO", 2, "refactor this method"));

        assertThat(result.get(1).items())
                .containsExactly(new TodoItem("FIXME", 2, "broken on edge case"));
    }

    @Test
    void ignoresConfiguredDirectories() {
        List<FileTodos> result = service.scan(tempDir);

        assertThat(result)
                .extracting(FileTodos::filePath)
                .noneMatch(path -> path.contains("node_modules"));
    }

    @Test
    void throwsWhenRootIsNotADirectory() throws IOException {
        Path file = tempDir.resolve("plain.txt");
        Files.writeString(file, "not a directory");

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.scan(file))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void returnsEmptyListWhenNoTodosOrFixmesArePresent() throws IOException {
        Path emptyDir = tempDir.resolve("empty");
        Files.createDirectories(emptyDir);
        Files.writeString(emptyDir.resolve("Clean.java"), "public class Clean {}\n");

        List<FileTodos> result = service.scan(emptyDir);

        assertThat(result).isEmpty();
    }

    @Test
    void findsMultipleTodosAndFixmesInTheSameFileInLineOrder() throws IOException {
        Path dir = tempDir.resolve("multi");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("Multi.java"), """
                public class Multi {
                    // TODO first thing
                    void a() {}
                    // FIXME second thing
                    void b() {}
                }
                """);

        List<FileTodos> result = service.scan(dir);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).items())
                .containsExactly(
                        new TodoItem("TODO", 2, "first thing"),
                        new TodoItem("FIXME", 4, "second thing"));
    }

    @Test
    void doesNotDescendIntoIgnoredDirectories() throws IOException {
        Path bigIgnoredDir = tempDir.resolve("node_modules").resolve("nested");
        Files.createDirectories(bigIgnoredDir);
        Files.writeString(bigIgnoredDir.resolve("deep.js"), "// TODO deeply nested, should never be visited");

        List<FileTodos> result = service.scan(tempDir);

        assertThat(result)
                .extracting(FileTodos::filePath)
                .noneMatch(path -> path.contains("node_modules"));
    }

    @Test
    void stillFindsTodosInNonUtf8EncodedFiles() throws IOException {
        Path dir = tempDir.resolve("encoding");
        Files.createDirectories(dir);
        // "café" written as Windows-1252/ISO-8859-1 bytes is not valid UTF-8.
        Files.write(dir.resolve("Legacy.java"),
                "// TODO café edge case\n".getBytes(StandardCharsets.ISO_8859_1));

        List<FileTodos> result = service.scan(dir);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).items())
                .extracting(TodoItem::tag)
                .containsExactly("TODO");
    }
}

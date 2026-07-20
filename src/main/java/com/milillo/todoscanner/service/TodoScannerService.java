package com.milillo.todoscanner.service;

import com.milillo.todoscanner.model.FileTodos;
import com.milillo.todoscanner.model.TodoItem;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.MalformedInputException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Recursively scans a directory for TODO/FIXME comments and groups the results by file.
 * <p>
 * Files under well-known build/VCS/IDE directories (see {@link #IGNORED_DIR_NAMES}) are skipped,
 * as are files that can't be read as text. Results are sorted by relative file path.
 * <p>
 * This service is stateless and holds no persistent data: every call to {@link #scan(Path)}
 * performs a fresh, synchronous walk of the filesystem and returns a self-contained snapshot.
 * It is safe to call concurrently from multiple threads, as no shared mutable state is used.
 */
@Service
public class TodoScannerService {

    /**
     * Matches a bare {@code TODO} or {@code FIXME} keyword on a line, followed by an optional
     * {@code :} or {@code -} separator and then free-text (captured for {@link TodoItem#text()}).
     * Matching is comment-syntax agnostic; it does not require {@code //}, {@code #}, or any
     * other comment marker to precede the keyword.
     */
    private static final Pattern TODO_PATTERN =
            Pattern.compile("\\b(TODO|FIXME)\\b[:\\-]?\\s*(.*)");

    /**
     * Directory names that are skipped entirely during the scan, wherever they occur in the
     * tree under the scanned root. Typically VCS metadata, build output, or IDE state that is
     * either not source code or would otherwise blow up scan time (e.g. {@code node_modules}).
     */
    private static final Set<String> IGNORED_DIR_NAMES =
            Set.of(".git", "node_modules", "target", "build", ".idea", ".vscode", "dist", "out");

    /**
     * Scans {@code rootDir} for TODO/FIXME comments.
     * <p>
     * Walks the directory tree rooted at {@code rootDir} (via {@link Files#walkFileTree}),
     * pruning any directory named in {@link #IGNORED_DIR_NAMES} so its contents are never
     * visited at all (as opposed to being visited and then filtered out afterwards). Each
     * remaining regular file is read as text and scanned line by line for the
     * {@link #TODO_PATTERN}; files that fail to decode as UTF-8 are retried as ISO-8859-1
     * (see {@link #scanFile}), and files that still can't be read are silently skipped
     * rather than aborting the whole scan. Files with no matches are omitted from the result.
     *
     * @param rootDir directory to scan, walked recursively
     * @return one {@link FileTodos} per file containing at least one match, sorted by relative path
     * @throws IllegalArgumentException if {@code rootDir} is not a directory
     * @throws UncheckedIOException     if the directory tree can't be walked (e.g. a permissions error)
     */
    public List<FileTodos> scan(Path rootDir) {
        if (!Files.isDirectory(rootDir)) {
            throw new IllegalArgumentException("Not a directory: " + rootDir);
        }

        List<FileTodos> results = new ArrayList<>();

        try {
            Files.walkFileTree(rootDir, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    if (!dir.equals(rootDir) && IGNORED_DIR_NAMES.contains(dir.getFileName().toString())) {
                        return FileVisitResult.SKIP_SUBTREE;
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (attrs.isRegularFile()) {
                        List<TodoItem> items = scanFile(file);
                        if (!items.isEmpty()) {
                            results.add(new FileTodos(rootDir.relativize(file).toString(), items));
                        }
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException exc) {
                    // Unreadable file (e.g. permission denied, deleted mid-walk); skip it.
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to walk directory: " + rootDir, e);
        }

        results.sort(Comparator.comparing(FileTodos::filePath));
        return results;
    }

    /**
     * Reads {@code file} as text and scans it line by line for {@link #TODO_PATTERN} matches.
     * Decoding is attempted as UTF-8 first; if the file contains a byte sequence that isn't
     * valid UTF-8 (e.g. a UTF-16 or Windows-1252-encoded file), it is retried as ISO-8859-1,
     * which maps every byte to a character and therefore never fails to decode, so text-like
     * files in a non-UTF-8 encoding are still scanned instead of being silently dropped.
     * Failure to read the file at all (I/O error) is treated as "no matches" rather than
     * propagated, so a single unreadable file doesn't fail the whole scan.
     *
     * @param file regular file to scan; assumed to already be outside any ignored directory
     * @return matches found in {@code file}, in ascending line-number order, or an empty list
     *         if the file can't be read
     */
    private List<TodoItem> scanFile(Path file) {
        List<String> lines;
        try {
            lines = Files.readAllLines(file);
        } catch (MalformedInputException e) {
            try {
                lines = Files.readAllLines(file, StandardCharsets.ISO_8859_1);
            } catch (IOException retryFailure) {
                return List.of();
            }
        } catch (IOException e) {
            // Binary or otherwise unreadable file; skip it.
            return List.of();
        }

        List<TodoItem> items = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            Matcher matcher = TODO_PATTERN.matcher(lines.get(i));
            if (matcher.find()) {
                String tag = matcher.group(1);
                String text = matcher.group(2).trim();
                items.add(new TodoItem(tag, i + 1, text));
            }
        }
        return items;
    }
}

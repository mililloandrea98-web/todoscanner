package com.milillo.todoscanner.service;

import com.milillo.todoscanner.model.FileTodos;
import com.milillo.todoscanner.model.TodoItem;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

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
     * Walks the directory tree rooted at {@code rootDir} (via {@code Files.walk}),
     * skipping any path that has an ignored directory name (see {@link #IGNORED_DIR_NAMES})
     * as one of its components. Each remaining regular file is read as text and scanned
     * line by line for the {@link #TODO_PATTERN}; files that fail to read as text (e.g.
     * binaries, or files with an unsupported encoding) are silently skipped rather than
     * aborting the whole scan. Files with no matches are omitted from the result.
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

        try (Stream<Path> paths = Files.walk(rootDir)) {
            paths.filter(Files::isRegularFile)
                    .filter(path -> !isInIgnoredDir(rootDir, path))
                    .sorted(Comparator.comparing(rootDir::relativize, TodoScannerService::compareRelativePaths))
                    .forEach(file -> {
                        List<TodoItem> items = scanFile(file);
                        if (!items.isEmpty()) {
                            results.add(new FileTodos(rootDir.relativize(file).toString(), items));
                        }
                    });
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to walk directory: " + rootDir, e);
        }

        return results;
    }

    /**
     * Checks whether {@code file} lives under any directory named in {@link #IGNORED_DIR_NAMES},
     * relative to {@code rootDir}. Used to prune ignored subtrees before they're scanned.
     *
     * @param rootDir root of the scan; {@code file} is relativized against it before inspection
     * @param file    candidate file being considered for scanning
     * @return {@code true} if any path segment between {@code rootDir} and {@code file} is an ignored directory name
     */
    private boolean isInIgnoredDir(Path rootDir, Path file) {
        Path relative = rootDir.relativize(file);
        for (Path part : relative) {
            if (IGNORED_DIR_NAMES.contains(part.toString())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Reads {@code file} as text and scans it line by line for {@link #TODO_PATTERN} matches.
     * Failure to read the file (binary content, unsupported encoding, I/O error) is treated as
     * "no matches" rather than propagated, so a single unreadable file doesn't fail the whole scan.
     *
     * @param file regular file to scan; assumed to already be outside any ignored directory
     * @return matches found in {@code file}, in ascending line-number order, or an empty list
     *         if the file can't be read as text
     */
    private List<TodoItem> scanFile(Path file) {
        List<TodoItem> items = new ArrayList<>();
        List<String> lines;
        try {
            lines = Files.readAllLines(file);
        } catch (IOException | UncheckedIOException e) {
            // Binary or unreadable file (e.g. non-UTF8 content); skip it.
            return items;
        }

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

    /**
     * Lexicographically compares two relative paths by their string form, used to produce
     * a deterministic, alphabetical file order in the scan results.
     *
     * @param a first relative path
     * @param b second relative path
     * @return a negative, zero, or positive value per {@link String#compareTo(String)} on {@code a} vs {@code b}
     */
    private static int compareRelativePaths(Path a, Path b) {
        return a.toString().compareTo(b.toString());
    }
}

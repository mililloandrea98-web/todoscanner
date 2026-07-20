package com.milillo.todoscanner.model;

import java.util.List;

/**
 * All TODO/FIXME items found in a single file.
 * <p>
 * Produced by {@link com.milillo.todoscanner.service.TodoScannerService#scan(java.nio.file.Path)},
 * which emits one instance per file that contains at least one match; files with no matches
 * are omitted entirely rather than represented with an empty {@link #items()} list.
 *
 * @param filePath path of the file, relative to the scanned root directory (forward or platform
 *                 path separators, as produced by {@link java.nio.file.Path#toString()})
 * @param items    matches found in the file, in the order they appear (i.e. ascending line number)
 */
public record FileTodos(String filePath, List<TodoItem> items) {
}

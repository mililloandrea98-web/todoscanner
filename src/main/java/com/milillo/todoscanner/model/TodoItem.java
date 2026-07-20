package com.milillo.todoscanner.model;

/**
 * A single TODO/FIXME match found in a file.
 * <p>
 * Instances are created by
 * {@link com.milillo.todoscanner.service.TodoScannerService}, one per matching line.
 * The match itself is language-agnostic: it looks for the bare keyword on a line,
 * regardless of the surrounding comment syntax ({@code //}, {@code #}, {@code <!-- -->}, etc.).
 *
 * @param tag        the matched keyword, exactly as it appears in the source ({@code "TODO"} or {@code "FIXME"})
 * @param lineNumber 1-based line number within the file where the match occurs
 * @param text       free-text remainder of the line after the tag and an optional
 *                   {@code ":"} or {@code "-"} separator, with leading/trailing whitespace trimmed;
 *                   may be empty if the tag has no accompanying text
 */
public record TodoItem(String tag, int lineNumber, String text) {
}

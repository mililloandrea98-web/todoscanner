# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

- Build: `mvn compile`
- Run all tests: `mvn test`
- Run a single test class: `mvn test -Dtest=TodoScannerServiceTest`
- Run a single test method: `mvn test -Dtest=TodoScannerServiceTest#findsTodosAndFixmesGroupedByFileSortedAlphabetically`
- Run the app: `mvn spring-boot:run` (starts on port `8080`, configured in [application.yml](src/main/resources/application.yml))
- Package: `mvn package`

Requires Java 17 and Maven. (Note: this machine's default `java` on PATH may resolve to an older JDK — verify with `java -version` before building if `mvn` fails with a release-version error.)

## Architecture

Single-purpose Spring Boot Web app: given a filesystem path, it recursively scans for `TODO`/`FIXME` comments and returns them grouped by file via a REST endpoint. No database, no persistence — every scan is a synchronous, stateless filesystem walk triggered per-request.

Request flow: `TodoScanController` (`web/`) → `TodoScannerService` (`service/`) → returns `List<FileTodos>`, each wrapping a `List<TodoItem>` (`model/`).

Key design points in `TodoScannerService`:
- Walks the directory tree with `Files.walk`, skipping any path component matching `IGNORED_DIR_NAMES` (`.git`, `node_modules`, `target`, `build`, `.idea`, `.vscode`, `dist`, `out`).
- Matches `TODO`/`FIXME` per line via a single regex (`TODO_PATTERN`); unreadable/binary files are skipped silently rather than failing the whole scan.
- Results are sorted by file path (relative to the scanned root) for deterministic output.
- Throws `IllegalArgumentException` if the given path isn't a directory; `GlobalExceptionHandler` (`web/`) turns that into a `400` with a JSON `{"error": ...}` body instead of a `500`.

## API

`GET /api/todos?path=<absolute-path-to-scan>` → `List<FileTodos>` (see [README.md](README.md) for a sample response).

# AGENT.md

## Goal

Provide a reliable pure-Java PDF/A conversion library backed by an externally
installed Ghostscript executable, with an optional Spring Boot 4 starter.

## Scope

- Convert PDF files and byte arrays to PDF/A-1b, PDF/A-2b, and PDF/A-3b.
- Support compression, optional image downsampling, font embedding, metadata,
  and validated ICC color profiles.
- Read basic PDF information and metadata with Apache PDFBox.
- Verify conversion output with veraPDF in CI tests only.
- Do not bundle Ghostscript or veraPDF in runtime artifacts.

## Repository layout

```text
bindings/java/              # Pure-Java pdfa-converter library (Java 11 target)
bindings/spring-boot-starter/ # Boot 4 starter (Java 17 target)
conformance-tests/          # Non-published veraPDF conformance module
examples/java-basic/        # Runnable Java example
examples/java-integration/  # Integration tests and PDF fixtures
examples/spring-boot-basic/ # Runnable Spring Boot example
```

## Core Java design

- `PdfAConverter` is the public API; `PdfAOptions` carries immutable options.
- `ProcessRunner` invokes processes with `ProcessBuilder`, bounded output capture,
  timeout handling, and descendant termination.
- `GhostscriptLocator` resolves explicit path, `GS_PATH`, `PATH`, and common
  installation paths.
- `GhostscriptArguments` constructs arguments and PDFMARK prefix/docinfo data.
  It always uses explicit true/false flags and validated ICC profile data.
- `IccProfile` validates ICC headers/signatures/color spaces, reads descriptions,
  and derives Ghostscript color strategy and output-intent values.
- `OutputTransaction` stages output in the destination directory, rejects
  input/output aliasing, preserves existing permissions, and atomically replaces
  the target.
- `PdfMetadataReader` uses Apache PDFBox and secure XML parsing for Info/XMP
  metadata and declared PDF/A level.
- Independent operations may run concurrently; close waits for active operations.

## Quality gates

- Core unit tests: `mvn -B -f bindings/java/pom.xml test`
- Integration tests: `mvn -B -f examples/java-integration/pom.xml test`
- Starter tests: `mvn -B -f bindings/spring-boot-starter/pom.xml test`
- veraPDF conformance: install core, then
  `mvn -B -f conformance-tests/pom.xml test`
- Cross-platform Java CI on Linux, macOS, and Windows across Java 11/17/21/25
  (starter on 17/21/25).
- Spring Boot compatibility matrix against Boot 4.0.x, 4.1.x, and 4.2.x.

VeraPDF is a test-scoped dependency in the non-published `conformance-tests`
module only. Never add it to runtime dependencies.

## Development

Prerequisites: JDK 25, Maven 3.8+, Ghostscript 10.x and ICC profiles.

```bash
mvn -B -f bindings/java/pom.xml clean install
mvn -B -f examples/java-integration/pom.xml test
mvn -B -f conformance-tests/pom.xml test
```

Coding rules:

- Keep the core library Java 11 compatible and the starter Java 17 compatible.
- Use `maven.compiler.release`; do not use source/target alone.
- Document public Java APIs with Javadoc (`doclint: all`).
- Always pass paths to processes as argument-list entries; never use a shell.
- Keep PDF/A conversion output atomic and preserve existing output on failure.
- Update tests and documentation for behavior changes.
- Follow conventional commit messages.

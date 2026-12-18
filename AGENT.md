# AGENT.md

## Goal

Build a cross-language PDF/A conversion library with a Rust core, a
Ghostscript backend, and a Java package published to Maven Central.

## Principles

## Repository Layout

This project **must use a monorepo**.

All Rust crates, the Java binding, shared tests, CI workflows, and
examples live in a single repository.

Suggested structure:

``` text
pdfa/
├── crates/
│   ├── pdfa-core/
│   ├── pdfa-ghostscript/
│   ├── pdfa-ffi/
│   └── pdfa-cli/
├── bindings/
│   └── java/
├── examples/
│   └── java-integration/
└── .github/
```

Never split bindings into separate repositories unless there is a
compelling technical reason.

-   Keep the public API backend-agnostic.
-   Hide Ghostscript implementation details.
-   Expose a stable C ABI for language bindings.
-   Make Java usage feel like a pure Java library.
-   Write tests before exposing new public APIs.

------------------------------------------------------------------------

## Milestone 1 --- Project Bootstrap — ✅

### Tasks

-   [x] Create a Cargo workspace.
-   [x] Create crates:
    -   `pdfa-core`
    -   `pdfa-ghostscript`
    -   `pdfa-ffi`
    -   `pdfa-cli`
-   [x] Configure:
    -   rustfmt (`rustfmt.toml`)
    -   clippy (`clippy.toml`)
    -   CI (`.github/workflows/ci.yml`)
    -   documentation generation

### Deliverable

Workspace builds successfully.

------------------------------------------------------------------------

## Milestone 2 --- Core API — ✅

### Objective

Design a backend-independent API.

### Tasks

-   [x] Define conversion options (`ConversionOptions` + builder).
-   [x] Define PDF/A levels (`PdfALevel` enum, 8 levels).
-   [x] Define result types (`ConversionResult`, `ValidationResult`, `PdfInfo`).
-   [x] Define typed error model (`PdfAError` via `thiserror` — no backend names leaked).
-   [x] Define `Converter` trait (`convert`, `validate`, `info`).
-   [x] Add unit tests (17 tests).

### Deliverable

A stable API with no Ghostscript-specific concepts.

------------------------------------------------------------------------

## Milestone 3 --- Ghostscript Backend — ✅

### Tasks

-   [x] Detect Ghostscript executable (multi-method: `which`/`where`, `command -v`, direct spawn, 17 well-known paths).
-   [x] Detect operating system (Windows vs Unix paths, null device, exe names).
-   [x] Build CLI arguments (all 8 levels, tagged PDF, Unicode, ICC profiles, compression).
-   [x] Execute Ghostscript and capture stdout/stderr.
-   [x] Parse stderr into structured errors/warnings.
-   [x] Convert failures into typed errors.

### Deliverable

A backend implementing the core `Converter` trait.

------------------------------------------------------------------------

## Milestone 4 --- CLI — ✅

### Tasks

-   [x] `pdfa convert` — all options (level, validate, embed-fonts, compress, color-profile, metadata, ghostscript-path).
-   [x] `pdfa validate` — with level and ghostscript-path.
-   [x] `pdfa info` — file size, page count, age, format detection.
-   [x] CLI uses the same core API as the library.
-   [x] Restructured as library + binary for testability.

### Deliverable

Cross-platform executable (14 argument-parsing tests).

------------------------------------------------------------------------

## Milestone 5 --- Testing — ✅

### Build a PDF corpus

Programmatic generators in `tests/common/mod.rs`:
-   [x] valid PDFs (minimal, multi-page, with metadata)
-   [x] malformed PDFs (truncated, corrupted)

### Tasks

-   [x] Integration tests — 4 files, 25+ tests.
-   [x] Regression tests — covered by integration suite.
-   [x] Performance benchmarks — criterion in `benches/conversion.rs`.

### Deliverable

Reliable conversion across representative PDFs.

------------------------------------------------------------------------

## Milestone 6 --- FFI Layer — ✅

### Objective

Expose a stable C ABI.

### Tasks

-   [x] Export C-compatible functions (new/free, convert, validate, info, version).
-   [x] Handle memory ownership safely (opaque pointer, caller-supplied structs, free functions).
-   [x] Provide string allocation/free helpers (`pdfa_free_string`).
-   [x] ABI compatibility tests (15 tests: null-safety, double-free, struct layout, level roundtrips).
-   [x] C header file (`include/pdfa_converter.h`).

### Deliverable

Language-neutral native library.

------------------------------------------------------------------------

## Milestone 7 --- Java Binding — ✅

### Preferred approach

Use JNA first.

### Tasks

-   [x] Load native library automatically (JNA extracts from classpath resources).
-   [x] Wrap native API (JNA interface mapping C structs & functions).
-   [x] Map native errors to Java exceptions (`PdfAException`).
-   [x] Create builder-style API (`PdfAConverter.builder()...build()`).
-   [x] Native library (`libpdfa_ffi.so`) bundled inside the JAR at `src/main/resources/linux-x86-64/`.
-   [x] No `java.library.path` or `LD_LIBRARY_PATH` required at runtime.

### Target API

``` java
PdfAConverter converter = PdfAConverter.builder()
    .level(PdfALevel.PDFA_2B)
    .validate(true)
    .build();

converter.convert(input, output);
```

### Deliverable

Idiomatic Java library. JNA auto-extracts the platform-specific native library
from the JAR classpath. Ghostscript (`gs`) must still be installed on the
system PATH.

------------------------------------------------------------------------

## Milestone 8 --- Packaging

### Rust

Publish:

-   CLI
-   shared libraries

### Java

Publish to Maven Central.

The dependency should be the only requirement.

------------------------------------------------------------------------

## Milestone 9 --- Validation

Integrate veraPDF as an optional validation step after conversion.

Return validation details as structured results.

------------------------------------------------------------------------

## Milestone 10 --- Continuous Integration

Run on every commit:

-   cargo fmt
-   cargo clippy
-   cargo test
-   Java tests
-   integration tests
-   PDF corpus conversion
-   PDF/A validation

Produce release artifacts for:

-   Windows x64
-   Linux x64
-   Linux ARM64
-   macOS Intel
-   macOS Apple Silicon

------------------------------------------------------------------------

## Milestone 11 --- Future Extensions

Possible additional backends:

-   Ghostscript
-   Commercial PDF engine
-   Cloud conversion service
-   Future Rust-native engine

The public API must remain unchanged.

------------------------------------------------------------------------

# Coding Rules

-   Keep crates small and focused.
-   Avoid leaking backend-specific concepts into `pdfa-core`.
-   Prefer composition over inheritance.
-   Return typed errors.
-   Write documentation for every public API.
-   Add tests for every bug fix.
-   Keep FFI surface minimal and stable.

# Definition of Done

-   Rust API stable.
-   Ghostscript backend implemented.
-   CLI functional.
-   Stable C ABI.
-   Java binding published to Maven Central.
-   CI green on all supported platforms.
-   PDF/A outputs validated with veraPDF.

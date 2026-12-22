# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [0.2.0] - 2026-12-22

### Added

- Pure-Java Ghostscript backend using `ProcessBuilder`, PDFBox metadata parsing, validated Gray/RGB/CMYK ICC profiles, explicit compression/downsampling/font flags, process timeouts, bounded output capture, safe path handling, and atomic output replacement.
- Non-published `conformance-tests` module using veraPDF 1.30.4 directly through its Java API, including negative controls and in-memory conversion validation.
- Spring Boot starter properties `pdfaconverter.downsample-images` (default false) and `pdfaconverter.image-dpi` (default 150).
- `PdfAConverter.Builder.timeout(Duration)` with a 60-second default.
- Optional builder limits `maxInputBytes`, `maxOutputBytes`, and `maxProcessOutputBytes`; defaults preserve unlimited/current behavior.
- Stateless `PdfAConverter.readInfo(Path)` API for metadata extraction without converter lifecycle or Ghostscript.
- Stable `PdfAErrorCode` values exposed by `PdfAException.errorCode()`; existing constructors remain compatible.
- japicmp API compatibility verification against the published `0.1.0` public API.
- Expanded veraPDF coverage for Unicode metadata, Gray/CMYK profiles, annotations/forms/attachments, malformed input and disabled font embedding.
- Spring Boot 4 starter CI compatibility matrix against the latest patch releases of Spring Boot `4.0.x`, `4.1.x`, and `4.2.x`.

### Changed

- Java library is now pure Java targeting Java 17, now the minimum runtime for both core and starter; tests use JUnit 6.1.3 and Surefire 3.6.1. Independent conversions may run concurrently, and `close()` waits for active operations.
- Converted output is staged in the destination directory and atomically replaces the target only after success; failed conversions preserve existing output.
- `InfoResult.pdfALevel()` is documented as the metadata-declared level, not a validation result.
- CI builds with JDK 25, runs Java/OS/JDK and Spring Boot compatibility matrices, and runs a dedicated veraPDF conformance job.
- CI supply chain hardening: pinned GitHub Action SHAs and exact build JDK, Maven 3.9.12 wrapper, Dependabot updates, CycloneDX runtime SBOMs, runtime license allowlist checks, OSV vulnerability scanning and pinned Spring Boot compatibility patch versions.
- Migrated the Spring Boot starter and example to Spring Boot `4.2.1` (Spring Framework `7.1.1`). Spring Boot dependencies are `provided` so the consuming application's Boot BOM controls runtime versions; the released `0.1.0` starter remains the Spring Boot 3 line.
- Bumped development artifacts and examples to `0.2.0-SNAPSHOT` after the `0.1.0` release.

### Removed

- Rust workspace, C ABI/header, JNA dependency, native library bundling, command-line interface, native release artifacts and native recovery tooling.

## [0.1.0] - 2026-12-19

### Added

- GitHub Release assets for every `v*` tag: CLI binaries and native FFI libraries for Linux x86-64/ARM64, macOS Intel/Apple Silicon, and Windows x86-64, plus Java artifacts and `SHA256SUMS`.
- GitHub Pages API documentation workflow publishing Javadoc for the Java library and Spring Boot starter.
- Maven Central release engineering: SCM/developer/issue metadata, sources JARs, Javadoc JARs (with doclint), GPG signing, and the Sonatype Central Publishing plugin in an opt-in `release` profile for `pdfa-converter` and `pdfa-converter-spring-boot-starter`.
- Tag-driven `Release` GitHub Actions workflow (`v*`) that builds all five native libraries, publishes both Maven Central artifacts, waits for Central synchronization, and verifies clean-project consumption with isolated Maven repositories.
- Added `RELEASING.md` documenting required secrets, namespace confirmation, and release steps.
- Cross-platform native packaging: CI builds `pdfa-ffi` for Linux x86-64/ARM64, macOS Intel/Apple Silicon, and Windows x86-64, tests the Java wrapper on JDK 11/17/21 and the Spring Boot starter on JDK 17/21 per platform, and assembles an all-platform Java JAR artifact.
- Maven profiles automatically bundle the current platform's `target/release` native library; `scripts/check-glibc-baseline.sh` enforces the Linux glibc 2.28 baseline, and `scripts/check-native-load.py` smoke-tests loading across representative Linux distributions in CI.
- Added optional Spring Boot 3 starter (`pdfa-converter-spring-boot-starter`) with `pdfaconverter.*` configuration properties, relaxed/environment binding, auto-configured `PdfAConverter` bean, configuration metadata, `ApplicationContextRunner` tests, and runnable example (`examples/spring-boot-basic`).
- Added Spring Boot 3 starter CI job covering JDK 17 and 21.
- In-memory PDF blob conversion: `Converter::convert_bytes` in `pdfa-core`, `pdfa_converter_convert_bytes` in the C ABI, and `PdfAConverter.convert(byte[])` returning `BlobConversionResult` in Java, with private temporary-file staging and guaranteed cleanup.
- Added `BlobConversionResult` Java type and `PdfABlobConversionResult` C ABI struct (`pdfa_converter_free_blob_result` releases output bytes and strings).
- Rust workspace with `pdfa-core`, `pdfa-ghostscript`, `pdfa-ffi`, and `pdfa-cli` crates.
- Backend-agnostic conversion API with PDF/A levels 1b, 1a, 2b, 2a, 2u, 3b, 3a, and 3u.
- Ghostscript conversion backend producing PDF/A-1b, PDF/A-2b, and PDF/A-3b output with embedded ICC output intents.
- Document metadata support (`title`, `author`, `subject`, `creator`) during conversion.
- Metadata extraction for title, author, subject, creator, producer, creation date, page count, encryption status, and detected PDF/A level.
- Command-line interface with `convert` and `info` commands, including metadata, color profile, compression, font embedding, and custom Ghostscript path options.
- CLI `info` command reports full extracted metadata, encryption status, and detected PDF/A level without requiring Ghostscript.
- C-compatible FFI layer and C header.
- JNA-based Java wrapper with a builder-style API, including custom Ghostscript path support.
- Java integration test project backed by local fixtures (no network dependency).
- Runnable Java example project.
- Open-source project documentation: README, contribution guide, code of conduct, security policy, and changelog.
- MIT License text and package metadata.

### Changed

- Removed the committed single-platform Linux x86-64 native library; native libraries are now built and bundled from CI or local `cargo build` output.
- Java package renamed from `ai.pdfa` to `tn.technes.pdfaconverter`.
- Java API now throws `PdfAException` for failed conversions and info operations.
- Ghostscript conversion now rejects unsupported accessible/Unicode (A/U) conversion levels with a clear error.
- CLI `convert` now accepts only supported conversion levels (`1b`, `2b`, `3b`), and `info` no longer accepts the unused `--ghostscript-path` option.

### Fixed

- Rust formatting and clippy configuration, and baseline Rust test failures.
- PDF structure checks before conversion.
- CI now runs Rust checks/tests and Java unit/integration tests on `develop` and pull requests.
- Repository metadata now points to GitHub; `Cargo.lock` is tracked for reproducible builds.
- Java `PdfAConverter` is now safe to close multiple times, rejects operations after close with `IllegalStateException`, validates null arguments, and always releases native result memory.
- Added Javadoc and package documentation for the public Java API and clarified thread-safety and error-handling behavior.
- Hardened the C FFI: validated PDF/A levels without invalid enum decoding, added null-path checks, contained panics across `extern "C"`, handled non-UTF-8 Unix paths, and documented zero-initialization/ownership rules.
- Extended the C ABI and Java API with conversion warnings, complete PDF metadata fields, and a custom Ghostscript path option.
- Info extraction now reads PDF metadata (Info dictionary and XMP), page count, encryption status, and PDF/A level using lopdf.
- Java integration tests now verify metadata output, custom Ghostscript path handling, and failure/reuse behavior.
- Added end-to-end CLI tests for conversion with metadata, Ghostscript path, info output, and exit codes; refactored CLI argument plumbing.

[0.2.0]: https://github.com/bfchiheb/PdfAConverter/compare/v0.1.0...v0.2.0
[0.1.0]: https://github.com/bfchiheb/PdfAConverter/releases/tag/v0.1.0

# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- Rust workspace with `pdfa-core`, `pdfa-ghostscript`, `pdfa-ffi`, and `pdfa-cli` crates.
- Backend-agnostic conversion API with PDF/A levels 1b, 1a, 2b, 2a, 2u, 3b, 3a, and 3u.
- Ghostscript conversion backend.
- Command-line interface with `convert`, `validate`, and `info` commands.
- C-compatible FFI layer and C header.
- JNA-based Java wrapper with a builder-style API.
- Java integration test project.
- Open-source project documentation: README, contribution guide, code of conduct, security policy, and changelog.
- MIT License text and package metadata.

### Changed

- Java package renamed from `ai.pdfa` to `tn.technes.pdfaconverter`.

### Fixed

- Rust formatting and clippy configuration, and baseline Rust test failures.
- Basic PDF structure checks before conversion and a PDF/A metadata pre-check during validation.
- CI now runs Rust checks/tests and Java unit/integration tests on `develop` and pull requests.
- Repository metadata now points to GitHub; `Cargo.lock` is tracked for reproducible builds.
- Java `PdfAConverter` is now safe to close multiple times, rejects operations after close with `IllegalStateException`, validates null arguments, and always releases native result memory.
- Java API now throws `PdfAException` for failed conversions and info operations; validation still reports non-compliance through `ValidationResult`.
- Added Javadoc and package documentation for the public Java API and clarified thread-safety and error-handling behavior.
- Hardened the C FFI: validated PDF/A levels without invalid enum decoding, added null-path checks, contained panics across `extern "C"`, handled non-UTF-8 Unix paths, and documented zero-initialization/ownership rules.
- Extended the C ABI and Java API with conversion/validation warnings, validation level, complete PDF metadata fields, and a custom Ghostscript path option.

[Unreleased]: https://github.com/bfchiheb/PdfAConverter/commits/develop

# Contributing to PDF/A Converter

Thank you for your interest in contributing. This document describes the development workflow and expectations for contributions.

## Code of Conduct

By participating in this project, you agree to abide by the [Code of Conduct](CODE_OF_CONDUCT.md). Please report unacceptable behavior privately to the project maintainers through GitHub at https://github.com/bfchiheb/PdfAConverter/security/advisories/new.

## Licensing

This project is licensed under the MIT License. By submitting a pull request or otherwise contributing, you agree that your contribution will be licensed under the same terms, unless you explicitly state otherwise.

## Branching and Review Workflow

- `develop` is the integration branch. All changes target `develop`.
- `main` holds stable releases only and is updated from `develop` at release time.
- Create a focused branch for each change, for example `feature/java-lifecycle`, `fix/metadata-options`, or `step/01-open-source-foundation`.
- Open a pull request against `develop`. Each pull request is reviewed before merging.
- Keep changes small and scoped to a single concern. Avoid mixing refactoring with behavior changes.
- Do not commit build outputs (`target/`, `*.class`, generated JARs) or IDE metadata (`.idea/`).

## Development Setup

Prerequisites:

- Rust 1.70+ (`rustup`)
- Ghostscript 10.x on `PATH` (with its ICC profiles)
- JDK 11+ and Maven 3.8+ for Java wrapper work

Build and test the Rust workspace:

```bash
cargo build --all
cargo test --all
```

Run formatting and lints before submitting:

```bash
cargo fmt --all -- --check
cargo clippy --all-targets --all-features -- -D warnings
```

Build and test the Java wrapper:

```bash
cargo build --release -p pdfa-ffi
mkdir -p bindings/java/src/main/resources/linux-x86-64
cp target/release/libpdfa_ffi.so bindings/java/src/main/resources/linux-x86-64/
(cd bindings/java && mvn test)
```

## Coding Guidelines

- Keep `pdfa-core` backend-agnostic; do not leak Ghostscript-specific concepts into it.
- Return typed errors from Rust APIs.
- Document every public API item in Rust and Java.
- Add tests for new behavior and for every bug fix.
- Preserve the C ABI contract; update `crates/pdfa-ffi/include/pdfa_converter.h` and ABI tests when it changes.
- Do not bundle Ghostscript binaries or link Ghostscript libraries into this project. Ghostscript is an external runtime dependency invoked as a separate process.
- Follow the existing formatting and style of the surrounding code.

## Commit Messages

Write concise, imperative commit messages that describe the change, for example:

```text
Fix double-close crash in PdfAConverter
Add metadata support to Ghostscript backend
```

## Pull Request Checklist

- [ ] The change is focused and described in the pull request.
- [ ] Rust tests pass (`cargo test --all`).
- [ ] Formatting and clippy pass (`cargo fmt --check`, `cargo clippy ... -D warnings`).
- [ ] Java tests and integration tests pass when the Java wrapper or FFI is affected.
- [ ] Public APIs are documented.
- [ ] Documentation and `CHANGELOG.md` are updated when behavior changes.
- [ ] No build outputs, secrets, or unrelated files are included.

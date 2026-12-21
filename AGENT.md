# AGENT.md

## Goal

Build a reliable, cross-language PDF/A conversion library with a Rust core, a
Ghostscript backend, a C FFI, and an idiomatic Java library distributed through
Maven Central.

## Scope

This library is conversion-focused:

- Convert PDF files to PDF/A-1b, PDF/A-2b, and PDF/A-3b.
- Support document metadata, compression, font embedding, and ICC color
  profile options.
- Extract basic PDF information and metadata.
- Expose the same functionality through Rust, CLI, C ABI, and Java.

PDF/A conformance validation is explicitly **not** provided by this library.
Users who need formal validation should use an external validator.

## Repository Layout

This project uses a monorepo:

```text
pdfa/
├── crates/
│   ├── pdfa-core/          # Backend-agnostic API, options, types, errors
│   ├── pdfa-ghostscript/   # Ghostscript backend, ICC discovery, metadata extraction
│   ├── pdfa-ffi/           # C ABI, header, native library
│   └── pdfa-cli/           # `pdfa` command-line tool
├── bindings/
│   ├── java/               # JNA-based Java wrapper
│   └── spring-boot-starter/ # Optional Spring Boot 4 auto-configuration (Java 17+)
├── examples/
│   ├── java-integration/   # Java integration tests
│   ├── java-basic/         # Runnable Java example
│   └── spring-boot-basic/  # Runnable Spring Boot starter example
├── RELEASING.md            # Release checklist and Maven Central secrets
├── scripts/
│   ├── check-glibc-baseline.sh # Linux native glibc floor check (2.28)
│   └── check-native-load.py    # Native library load smoke test
└── .github/workflows/      # CI, cross-platform, release, and API docs workflows
```

## Architecture

### `pdfa-core`

- Backend-agnostic public API, including file-based `convert` and in-memory `convert_bytes` (blob) conversion on the `Converter` trait.
- `BlobConversionResult` (converted bytes + warnings); blob conversion stages input/output in a private temporary directory removed on success and failure.
- `ConversionOptions` + builder (`level`, `embed_fonts`, `compress`,
  `color_profile`, `title`, `author`, `subject`, `creator`).
- `PdfALevel` enum, `ConversionResult`, `PdfInfo`, and typed `PdfAError`.
- `Converter` trait with `convert`, `convert_bytes`, and `info`.

### `pdfa-ghostscript`

- Implements `Converter` by invoking the system Ghostscript executable.
- Discovers Ghostscript via explicit path, `PATH`, and common install locations.
- Generates a PDF/A prefix with an embedded ICC output intent and passes
  `--permit-file-read` to Ghostscript.
- Applies metadata through DOCINFO PDFMARK after the input file.
- Rejects PDF/A-1a/2a/2u/3a/3u conversion (Ghostscript only produces B-level
  conformance).
- Extracts PDF information with `lopdf` and XMP/Info metadata parsing.
- Captures Ghostscript stderr as structured warnings/errors.

### `pdfa-ffi`

- Stable C ABI with opaque converter handles and caller-owned option/result
  structs.
- Null-pointer safety, validated level decoding, panic containment across
  `extern "C"`, and documented memory ownership.
- Blob conversion via `pdfa_converter_convert_bytes` / `PdfABlobConversionResult`; output bytes are freed with `pdfa_converter_free_blob_result`.
- Result structs must be zero-initialized by callers; string fields are freed
  with the matching `pdfa_converter_free_*` function.
- C header lives at `crates/pdfa-ffi/include/pdfa_converter.h`.

### `pdfa-cli`

- `pdfa convert` with level, embedding, compression, color profile, metadata,
  and Ghostscript path options.
- `pdfa info` for metadata and basic file information.

### Java binding

- Package: `tn.technes.pdfaconverter` (groupId `tn.technes`, artifactId
  `pdfa-converter`).
- Uses JNA (5.19.1) and loads the bundled native library from classpath resources.
- On JDK 24+, native access is restricted (JEP 472): the tests, Spring Boot
  example, and CI pass `--enable-native-access=ALL-UNNAMED`; executable JARs set
  the `Enable-Native-Access: ALL-UNNAMED` manifest attribute. JDK 11-23 do not
  require the option.
- Builder API with `level`, `embedFonts`, `compress`, `colorProfile`, metadata,
  and `ghostscriptPath`.
- `convert` (file paths or `byte[]` bytes) and `info` throw `PdfAException` on failure; null arguments throw
  `NullPointerException`; operations after `close()` throw
  `IllegalStateException`.
- Blob conversion returns `BlobConversionResult` (`data()`, `size()`, `warnings()`); temporary files are library-owned and cleaned up automatically.
- `close()` is idempotent and converter operations are synchronized.
- No native binaries are committed. Maven profiles auto-bundle
  `target/release` output for the current platform (Linux x86-64/ARM64, macOS
  Intel/Apple Silicon, Windows x86-64); cross-platform CI builds all five and
  assembles an all-platform JAR via `bindings/java/target/native-resources`
  (overridable with `-Dpdfa.native.bundle.dir`).

### Spring Boot 4 starter

- Optional module `bindings/spring-boot-starter` with artifactId
  `pdfa-converter-spring-boot-starter`; built against Spring Boot `4.2.1` and
  targeting Java 17+ while the core Java library remains Java 11+.
- CI consumes the built starter against the latest patch releases of Spring Boot
  `4.0.x`, `4.1.x`, and `4.2.x` to verify backward compatibility.
- Spring Boot dependencies are `provided` so the consuming application's Boot
  BOM controls runtime versions.
- `PdfAProperties` (`@ConfigurationProperties(prefix = "pdfaconverter")`) supports
  relaxed binding for level (`1b`/`2b`/`3b`), embed-fonts, compress,
  color-profile, metadata, and ghostscript-path.
- `PdfAConverterAutoConfiguration` (`@AutoConfiguration`,
  `@EnableConfigurationProperties`, `@ConditionalOnMissingBean`) registers a
  singleton `PdfAConverter` bean and is listed in
  `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`.
- Spring invokes inferred `close()` when the application context shuts down.
- `ApplicationContextRunner` tests cover defaults, binding/aliases, relaxed
  env binding, unsupported-level failure, bean backoff, lifecycle, and
  conversion; configuration metadata processor generates property metadata.
- Runnable example in `examples/spring-boot-basic` with `application.properties`.

### Release engineering

- Both Java modules publish Maven Central metadata: SCM, developers, issue
  management, sources JAR, Javadoc JAR, GPG signatures, and the Sonatype
  Central Publishing plugin in the opt-in `release` Maven profile.
- `.github/workflows/release.yml` is tag-driven (`v*`): builds all five native
  libraries and CLI binaries (Linux glibc <= 2.28), sets POM versions from the
  tag, publishes `pdfa-converter` then `pdfa-converter-spring-boot-starter`,
  creates a GitHub Release with CLI/native/Java assets and `SHA256SUMS`, and
  verifies clean-project consumption of both artifacts from Maven Central.
- `.github/workflows/docs.yml` builds Javadoc for both Java modules and deploys
  it to GitHub Pages.
- `.github/workflows/recover-github-release.yml` (`workflow_dispatch`) rebuilds
  GitHub Release assets from an existing Release run's artifacts without
  republishing to Maven Central; `scripts/prepare-github-release-assets.sh`
  assembles/checksums assets and works with nested artifact layouts.
- Required secrets and the release checklist are documented in `RELEASING.md`.

## Dependencies and Licensing

- Project license: MIT (see `LICENSE`).
- Ghostscript is an external runtime executable and is **not** bundled or
  linked. It is distributed under AGPL-3.0 or a commercial license by Artifex;
  users are responsible for complying with its terms.
- Do not bundle Ghostscript binaries or link Ghostscript libraries into this
  project.

## Development

Prerequisites:

- Rust 1.70+ (`rustup`)
- Ghostscript 10.x on `PATH` with its ICC profiles
- JDK 25 and Maven 3.8+ for Java builds; the core targets Java 11 and the
  Spring Boot starter targets Java 17 via `maven.compiler.release`

Commands:

```bash
cargo build --all
cargo fmt --all -- --check
cargo clippy --all-targets --all-features -- -D warnings
cargo test --all
```

Java wrapper:

```bash
cargo build --release -p pdfa-ffi
(cd bindings/java && mvn -B clean install)
(cd examples/java-integration && mvn -B test)
```

Maven automatically bundles the current platform's `target/release` native
library into the JAR. Native binaries are not committed; the cross-platform
Linux native libraries are built in `manylinux_2_28` containers;
the workflow verifies glibc <= 2.28 via `scripts/check-glibc-baseline.sh`,
smoke-tests loading the bundled JAR on representative glibc 2.28+ distros, and
tests Java and the Spring Boot starter across the platform/JDK matrix.

`Cargo.lock` is tracked for reproducible builds.

## Quality Gates

CI runs on `develop`, `main`, and pull requests:

- Rust formatting check
- Clippy with `-D warnings`
- Rust unit and integration tests
- Java wrapper tests
- Java integration tests
- CI builds, packages, and generates Javadoc with JDK 25 while targeting Java 11 for the core and Java 17 for the starter/example
- Spring Boot 4 starter tests on JDK 25; built starter compatibility example on JDK 17, 21, and 25 against the latest Spring Boot `4.0.x`, `4.1.x`, and `4.2.x` patch releases
- Cross-platform native builds and Java/starter tests on Linux x86-64/ARM64, macOS Intel/Apple Silicon, and Windows x86-64 across JDK 11/17/21/25 (starter on 17/21/25)
- Linux glibc baseline check (<= 2.28) and distro smoke tests (AlmaLinux 8/9, Amazon Linux 2023, Debian 12/13, Ubuntu 22.04/24.04)
- Tag-driven Maven Central release workflow with signed artifacts, GitHub Release CLI/native assets, and clean-project consumption verification
- Javadoc GitHub Pages deployment workflow (`docs.yml`)
- Javadoc lint (`javadoc -Xdoclint:all`) when Java sources change

Every behavior change should include tests and updated documentation/changelog
where relevant.

## Coding Rules

- Keep crates small and focused.
- Do not leak Ghostscript-specific concepts into `pdfa-core`.
- Hide backend details behind the `Converter` trait.
- Return typed errors from Rust APIs.
- Document every public Rust and Java API.
- Add tests for every bug fix and new behavior.
- Keep the C ABI minimal, stable, and documented.
- Update `crates/pdfa-ffi/include/pdfa_converter.h` whenever the ABI changes.
- Keep Java usage idiomatic and self-contained.
- Do not bundle or link external executables (Ghostscript).
- Follow conventional commit messages: `<type>: <one-line description>`
  (`feat`, `fix`, `doc`, `chore`, `refactor`, ...).

## Current Limitations / Open Work

- Linux native libraries target glibc 2.28+ (built in `manylinux_2_28` containers); supported platform/JDK matrix is enforced by cross-platform CI.
- Publishing release `0.1.0` requires verified `tn.technes` namespace ownership, repository release secrets (GPG key, Central Portal token), and GitHub Pages enabled for API docs.
- In-memory (byte/blob) conversion buffers the full input and output PDFs in memory; use the file-based API for very large documents.
- Spring Boot starter supports Spring Boot 4.x / Java 17, 21, and 25; Spring Boot 3 is supported only by the legacy `0.1.0` starter, and Spring Boot 2.x is not supported.
- Ghostscript backend supports conversion to PDF/A-1b, PDF/A-2b, and
  PDF/A-3b only.

## Definition of Done

- Rust API is documented, tested, and stable.
- Ghostscript backend produces valid PDF/A-1b/2b/3b outputs for supported inputs.
- CLI is functional and tested.
- C ABI is stable and documented with ABI tests.
- Java wrapper is documented, tested, and packaged.
- CI is green on all supported platforms.
- Maven Central release and cross-platform native artifacts are published.

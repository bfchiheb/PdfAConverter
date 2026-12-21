# PDF/A Converter

A PDF/A conversion toolkit with a Rust core, a Ghostscript backend, a command-line interface, and a JNA-based Java library.

> **Current release: 0.1.0.** The Java library and Spring Boot 3 starter are published to Maven Central. Spring Boot 4 support is under development for the `0.2.0-SNAPSHOT` line. The project remains pre-1.0, so APIs and native ABI may still evolve in later releases.

## Features

- Convert PDF files to PDF/A-1b, PDF/A-2b, and PDF/A-3b with Ghostscript, including embedded ICC output intents.
- Convert in-memory PDF bytes (blobs) to PDF/A bytes without caller-managed files, with automatic temporary-file cleanup.
- Apply document metadata (`title`, `author`, `subject`, `creator`) during conversion.
- Read PDF metadata, page count, encryption status, and detected PDF/A level.
- Backend-agnostic Rust core API (`pdfa-core`).
- Command-line tool (`pdfa`) with `convert` and `info` commands.
- Stable C ABI (`pdfa-ffi`) for native integration.
- Java 11+ wrapper using JNA with a builder-style API, supporting JDK 25 native-access restrictions.
- Prebuilt native libraries for Linux x86-64/ARM64, macOS Intel/Apple Silicon, and Windows x86-64, assembled into the Java JAR by CI.
- Optional Spring Boot 4 starter (`pdfa-converter-spring-boot-starter`) with `pdfaconverter.*` properties, auto-configuration, and converter lifecycle management (Java 17+).

## Project Status and Known Limitations

This is an early-stage project. Before relying on it in production, review these current limitations:

- **Maven Central:** core library and Spring Boot 3 starter version `0.1.0` are available from Maven Central. Snapshot builds are not published.
- **Spring Boot starter:** targets Spring Boot 4.x and requires Java 17+. It is built against Spring Boot `4.2.1` and CI verifies backward compatibility with the latest patch releases of `4.0.x`, `4.1.x`, and `4.2.x`. The core Java library remains Java 11 compatible; use starter `0.1.0` only with Spring Boot 3.
- **Java native library:** supported targets are Linux x86-64, Linux ARM64, macOS Intel, macOS Apple Silicon, and Windows x86-64. CI builds and bundles all five libraries into the release JAR. Local Maven builds bundle the current platform's `cargo build` output. On other platforms, provide `libpdfa_ffi` on `java.library.path`.
- **Linux glibc baseline:** Linux native libraries are built in `manylinux_2_28` containers and require glibc 2.28 or newer (verified by `scripts/check-glibc-baseline.sh`), covering RHEL/AlmaLinux/Rocky/Oracle Linux 8+, Ubuntu 20.04+, Debian 10+, and Amazon Linux 2023.
- **Ghostscript dependency:** Ghostscript (`gs`) must be installed and available on `PATH`, or supplied explicitly (Rust: `with_ghostscript_path`, CLI: `--ghostscript-path`, Java: `PdfAConverter.Builder.ghostscriptPath(Path)`). An ICC profile is required for the PDF/A output intent; an sRGB profile is auto-detected from standard Ghostscript/system locations, or configured via `color_profile`.
- **Supported conversion levels:** PDF/A-1b, PDF/A-2b, and PDF/A-3b. Ghostscript cannot produce accessible (a) or Unicode (u) conformance levels; requesting other levels is rejected with a clear error.
- **No built-in validation:** the library is conversion-focused and does not ship a PDF/A validator. Use an external validation tool if you need formal conformance certification.
- **Metadata extraction:** metadata is read from the PDF Info dictionary and XMP metadata when present. Fields absent from the source PDF remain unavailable (`null` / `None`).
- **Platform testing:** CI builds, packages, and generates Javadoc with JDK 25. Runtime tests cover the Java wrapper on all supported platforms with JDK 11, 17, 21, and 25. The Spring Boot 4 starter is tested on all supported platforms with JDK 17, 21, and 25 against Spring Boot `4.2.1`; backward compatibility with the latest patch releases of Spring Boot `4.0.x`, `4.1.x`, and `4.2.x` is verified on Linux x86-64 with JDK 17, 21, and 25.

## Requirements

- **Rust:** 1.70 or newer (install via [rustup](https://rustup.rs/)).
- **Ghostscript:** required for conversion. Tested with Ghostscript 10.x, including its ICC profiles.
- **Runtime Java (core library):** JDK 11 or newer and Maven 3.8+.
- **Runtime Java (Spring Boot starter):** JDK 17 or newer (including JDK 25) and Spring Boot 4.x with Maven 3.8+.
- **Build JDK:** JDK 25 with Maven 3.8+. Compilation uses `--release 11` for the core Java binding and examples and `--release 17` for the Spring Boot starter and example, so published bytecode retains the runtime targets above.

### Native access on JDK 24+

`pdfa-converter` loads its bundled Rust native library through JNA. JDK 24 introduced warnings for restricted native access (JEP 472); future JDKs will deny native access unless the application opts in. This applies to all JNI, JNA, and Foreign Function & Memory applications, but native access remains supported when enabled explicitly.

For class-path applications, start the JVM with:

```bash
java --enable-native-access=ALL-UNNAMED -cp ... your.Main
```

For executable JARs, add `Enable-Native-Access: ALL-UNNAMED` to `META-INF/MANIFEST.MF` instead; the Spring Boot example configures this in `maven-jar-plugin`. Applications using the module path can grant access only to JNA with `--enable-native-access=com.sun.jna`. JDK 17+ accepts `--enable-native-access`, so the same launch configuration works across JDK 17–25; JDK 11–23 work without it. The project's Maven profiles add the option automatically to tests and the Spring Boot example when running on JDK 24+.

## Platform Support

| Platform | Architecture | Bundled JNA resource |
|---|---|---|
| Linux | x86-64 | `linux-x86-64/libpdfa_ffi.so` |
| Linux | ARM64 | `linux-aarch64/libpdfa_ffi.so` |
| macOS | Intel (x86-64) | `darwin-x86-64/libpdfa_ffi.dylib` |
| macOS | Apple Silicon (ARM64) | `darwin-aarch64/libpdfa_ffi.dylib` |
| Windows | x86-64 | `win32-x86-64/pdfa_ffi.dll` |

Linux binaries target glibc 2.28+ and are built in CI inside `manylinux_2_28` containers (x86-64 and ARM64). CI also smoke-tests loading the bundled JAR library on AlmaLinux 8/9, Amazon Linux 2023, Debian 12/13, and Ubuntu 22.04/24.04. The cross-platform workflow builds each native library on its native runner, tests the Java wrapper across JDK 11/17/21/25 and the Spring Boot 4 starter across JDK 17/21/25, and assembles an all-platform JAR as a CI artifact.

### Verified support matrix

| Component | Java | Spring Boot | Tested platforms |
|---|---|---|---|
| `pdfa-converter` | 11, 17, 21, 25 | — | Linux x86-64/ARM64, macOS Intel/Apple Silicon, Windows x86-64 |
| `pdfa-converter-spring-boot-starter` | 17, 21, 25 | 4.0.x, 4.1.x, 4.2.x (latest patch; built with 4.2.1) | Linux x86-64 compatibility CI; all supported platforms with 4.2.1 |

## Installation

### Maven Central and development snapshots

Core Java library (available now):

```xml
<dependency>
    <groupId>tn.technes</groupId>
    <artifactId>pdfa-converter</artifactId>
    <version>0.1.0</version>
</dependency>
```

Spring Boot 4 starter (includes the core library transitively; `0.2.0-SNAPSHOT`, not yet published to Maven Central):

```xml
<dependency>
    <groupId>tn.technes</groupId>
    <artifactId>pdfa-converter-spring-boot-starter</artifactId>
    <version>0.2.0-SNAPSHOT</version>
</dependency>
```

### API documentation

Javadoc for the Java library and Spring Boot starter is published at:

https://bfchiheb.github.io/PdfAConverter/

Javadoc and sources JARs are also attached to the Maven Central artifacts.

## Third-Party Dependencies and Licensing

This project does **not** bundle or redistribute Ghostscript. The converter invokes a separately installed Ghostscript executable as an external process; no Ghostscript code is linked into this project's libraries, CLI, or JAR.

Ghostscript is distributed by Artifex Software under the GNU Affero General Public License v3 (AGPL-3.0) or a commercial license. If you install, redistribute, or offer network access to Ghostscript, you are responsible for complying with Ghostscript's license terms.

The MIT license of this project applies only to this project's own source code and artifacts.

## Building from Source

The project build uses JDK 25. Published artifacts target Java 11 for the core
library and Java 17 for the Spring Boot starter/example; the runtime JDK
matrix above verifies older runtimes.

### Rust workspace

```bash
cargo build --release --all
```

Run the CLI from source:

```bash
cargo run --package pdfa-cli -- --help
```

Run the Rust test suite:

```bash
cargo test --all
```

### Java library

The Java wrapper loads the native FFI library from classpath resources. Build the native library for the current platform first; Maven automatically bundles `target/release` output for the detected OS/architecture:

```bash
cargo build --release -p pdfa-ffi

cd bindings/java
mvn test
mvn install
```

No native binaries are committed to the repository. To assemble a JAR containing libraries for all supported platforms, stage them under `bindings/java/target/native-resources/<platform>/` (as the cross-platform CI workflow does) before running `mvn package`; override the staging directory with `-Dpdfa.native.bundle.dir=...` if needed.

Run the Java integration tests against the locally installed artifact:

```bash
cd examples/java-integration
mvn test
```

Run the standalone Java example (set `GS_PATH` if Ghostscript is not on `PATH`):

```bash
cd examples/java-basic
mvn -q compile exec:java \
  -Dexec.args="../java-integration/src/test/resources/complex-test.pdf /tmp/converted.pdf 2b"
```

### Spring Boot 4 starter

With the core library installed locally, build and install the starter with JDK 25 (published bytecode targets Java 17+):

```bash
cd bindings/spring-boot-starter
mvn test
mvn install
```

Run the Spring Boot example:

```bash
cd examples/spring-boot-basic
mvn -q spring-boot:run \
  -Dspring-boot.run.arguments="../java-integration/src/test/resources/complex-test.pdf /tmp/converted.pdf"
```

## Usage

### Java

```java
import tn.technes.pdfaconverter.ConversionResult;
import tn.technes.pdfaconverter.PdfAConverter;
import tn.technes.pdfaconverter.PdfAException;
import tn.technes.pdfaconverter.PdfALevel;

import java.nio.file.Path;

public class Example {
    public static void main(String[] args) {
        Path input = Path.of("input.pdf");
        Path output = Path.of("output.pdf");

        try (PdfAConverter converter = PdfAConverter.builder()
                .level(PdfALevel.PDFA_2B)
                .embedFonts(true)
                .compress(true)
                .build()) {

            ConversionResult result = converter.convert(input, output);
            System.out.println("Converted: " + result.outputPath());
        } catch (PdfAException e) {
            System.err.println("Conversion failed: " + e.getMessage());
        }
    }
}
```

### In-memory (blob) conversion

When files are managed elsewhere (for example, uploading to another service), convert PDF bytes directly:

```java
import tn.technes.pdfaconverter.BlobConversionResult;

import java.nio.file.Files;
import java.util.List;

byte[] input = Files.readAllBytes(Path.of("input.pdf"));
try (PdfAConverter converter = PdfAConverter.builder()
        .level(PdfALevel.PDFA_2B)
        .build()) {
    BlobConversionResult result = converter.convert(input);
    byte[] pdfaBytes = result.data();
    List<String> warnings = result.warnings();
}
```

The same capability is available from Rust as `Converter::convert_bytes(&[u8])` (returning `BlobConversionResult`) and from C as `pdfa_converter_convert_bytes` (free the result with `pdfa_converter_free_blob_result`).

- The library stages the input and generated output in a private temporary directory and deletes it on both success and failure.
- The input and converted PDFs are held in memory, and Java returns defensive copies of the byte array. For very large documents, prefer the file-based `convert(Path, Path)` API to reduce memory use.

**Configuration and error handling**

- `builder().ghostscriptPath(Path)` configures Ghostscript when it is not on `PATH`.
- `convert(...)` (both file and byte-array overloads) and `info(...)` throw `PdfAException` when an operation fails.
- Null arguments throw `NullPointerException`; operations after `close()` throw `IllegalStateException`.
- `close()` is idempotent. Converter instances are thread-safe, with operations serialized per instance.

### Spring Boot 4

The optional starter auto-configures a `PdfAConverter` bean from `pdfaconverter.*` properties and calls its `close()` method when the application context shuts down. It requires Java 17+ and Spring Boot 4.x. The starter is built against Spring Boot `4.2.1`; CI verifies backward compatibility by consuming the built artifact with the latest patch releases of Spring Boot `4.0.x`, `4.1.x`, and `4.2.x`. Spring Boot dependencies are `provided`, so the application's Boot BOM controls the runtime versions. Compatibility does not extend security support to older Boot lines; upgrade Spring Boot for upstream fixes.

```xml
<dependency>
    <groupId>tn.technes</groupId>
    <artifactId>pdfa-converter-spring-boot-starter</artifactId>
    <version>0.2.0-SNAPSHOT</version>
</dependency>
```

```properties
# src/main/resources/application.properties
pdfaconverter.level=2b
pdfaconverter.embed-fonts=true
pdfaconverter.compress=true
pdfaconverter.ghostscript-path=/usr/bin/gs
pdfaconverter.title=Annual Report
pdfaconverter.author=Example Corp
pdfaconverter.subject=Archive
pdfaconverter.creator=Report Generator
# pdfaconverter.color-profile=/usr/share/ghostscript/iccprofiles/srgb.icc
```

```java
@Service
public class DocumentService {
    private final PdfAConverter converter;

    public DocumentService(PdfAConverter converter) {
        this.converter = converter;
    }

    public byte[] convert(byte[] input) {
        return converter.convert(input).data();
    }
}
```

All properties support relaxed binding and environment variables such as `PDFACONVERTER_LEVEL` and `PDFACONVERTER_GHOSTSCRIPT_PATH`. Defining your own `PdfAConverter` bean disables auto-configuration.

| Property | Default | Description |
|---|---|---|
| `pdfaconverter.level` | `2b` | Target level: `1b`, `2b`, or `3b` (also accepts `PDFA_1B`/`PDF/A-1b` forms) |
| `pdfaconverter.embed-fonts` | `true` | Embed all fonts |
| `pdfaconverter.compress` | `true` | Enable content/image compression |
| `pdfaconverter.color-profile` | auto-detect | ICC color profile path |
| `pdfaconverter.ghostscript-path` | auto-detect | Explicit Ghostscript executable path |
| `pdfaconverter.title` | unset | Document title metadata |
| `pdfaconverter.author` | unset | Document author metadata |
| `pdfaconverter.subject` | unset | Document subject metadata |
| `pdfaconverter.creator` | unset | Document creator metadata |

See [`bindings/spring-boot-starter/README.md`](bindings/spring-boot-starter/README.md) for the starter-specific reference.

### Command line

Supported conversion levels are `1b`, `2b`, and `3b`.

```bash
# Convert to PDF/A-2b
cargo run --package pdfa-cli -- convert -i input.pdf -o output.pdf

# Convert with metadata and an explicit Ghostscript executable
cargo run --package pdfa-cli -- convert \
  -i input.pdf -o output.pdf \
  --level 3b \
  --title "Annual Report" \
  --author "Example Corp" \
  --subject "Archive" \
  --creator "Report Generator" \
  --ghostscript-path /usr/bin/gs

# Show metadata and basic file information (does not require Ghostscript)
cargo run --package pdfa-cli -- info -i output.pdf
```

`info` prints file size, page count, title, author, subject, creator, producer,
creation date, encryption status, detected PDF/A level, and format.
CLI usage errors exit with code `2`; runtime failures exit with code `1`.

## Releasing

Releases are tag-driven through `.github/workflows/release.yml`: pushing a `v*` tag builds all native libraries and CLI binaries, signs and publishes `pdfa-converter` and `pdfa-converter-spring-boot-starter` to Maven Central, creates a GitHub Release with CLI/native/Java assets and checksums, and verifies clean-project consumption. A separate `.github/workflows/docs.yml` workflow publishes the Javadoc site to GitHub Pages. See [`RELEASING.md`](RELEASING.md) for prerequisites, required repository secrets, and the release checklist.

## Repository Layout

```text
.
├── crates/
│   ├── pdfa-core/         # Backend-agnostic core types, options, and traits
│   ├── pdfa-ghostscript/  # Ghostscript backend implementation
│   ├── pdfa-ffi/          # C ABI, C header, and native library
│   └── pdfa-cli/          # Command-line interface
├── scripts/
│   ├── check-glibc-baseline.sh  # Verifies Linux native library glibc floor (2.28)
│   └── check-native-load.py     # Loads a native library as a compatibility smoke test
├── bindings/
│   ├── java/                    # JNA-based Java wrapper
│   └── spring-boot-starter/     # Optional Spring Boot 4 auto-configuration
├── examples/
│   ├── java-basic/              # Runnable Java conversion example
│   ├── java-integration/        # Java integration test project
│   └── spring-boot-basic/       # Runnable Spring Boot 4 starter example
├── RELEASING.md                 # Maven Central release process and secrets
└── .github/workflows/           # CI, cross-platform packaging, and release workflows
```

## Contributing

Contributions are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening an issue or pull request. All participants are expected to follow the [Code of Conduct](CODE_OF_CONDUCT.md).

To report a security vulnerability, follow [SECURITY.md](SECURITY.md) instead of opening a public issue.

## License

This project is licensed under the MIT License. See [LICENSE](LICENSE).

Third-party runtime dependencies, including Ghostscript, remain under their own licenses; see [Third-Party Dependencies and Licensing](#third-party-dependencies-and-licensing).

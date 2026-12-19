# PDF/A Converter

A PDF/A conversion toolkit with a Rust core, a Ghostscript backend, a command-line interface, and a JNA-based Java library.

> **Project status: pre-release (0.1.0).** The project is under active development. Public APIs, native ABI, and packaging may change before the first stable release. The Java library is not yet published to Maven Central.

## Features

- Convert PDF files to PDF/A-1b, PDF/A-2b, and PDF/A-3b with Ghostscript, including embedded ICC output intents.
- Convert in-memory PDF bytes (blobs) to PDF/A bytes without caller-managed files, with automatic temporary-file cleanup.
- Apply document metadata (`title`, `author`, `subject`, `creator`) during conversion.
- Read PDF metadata, page count, encryption status, and detected PDF/A level.
- Backend-agnostic Rust core API (`pdfa-core`).
- Command-line tool (`pdfa`) with `convert` and `info` commands.
- Stable C ABI (`pdfa-ffi`) for native integration.
- Java 11+ wrapper using JNA with a builder-style API.

## Project Status and Known Limitations

This is an early-stage project. Before relying on it in production, review these current limitations:

- **Maven Central:** not published yet. Build and install the Java library locally for now.
- **Java native library:** the JAR currently bundles a Linux x86-64 native library only. Other platforms must provide `libpdfa_ffi` on `java.library.path`.
- **Ghostscript dependency:** Ghostscript (`gs`) must be installed and available on `PATH`, or supplied explicitly (Rust: `with_ghostscript_path`, CLI: `--ghostscript-path`, Java: `PdfAConverter.Builder.ghostscriptPath(Path)`). An ICC profile is required for the PDF/A output intent; an sRGB profile is auto-detected from standard Ghostscript/system locations, or configured via `color_profile`.
- **Supported conversion levels:** PDF/A-1b, PDF/A-2b, and PDF/A-3b. Ghostscript cannot produce accessible (a) or Unicode (u) conformance levels; requesting other levels is rejected with a clear error.
- **No built-in validation:** the library is conversion-focused and does not ship a PDF/A validator. Use an external validation tool if you need formal conformance certification.
- **Metadata extraction:** metadata is read from the PDF Info dictionary and XMP metadata when present. Fields absent from the source PDF remain unavailable (`null` / `None`).
- **Platform testing:** automated testing is currently focused on Linux x86-64. Cross-platform packaging and CI coverage are in progress.

## Requirements

- **Rust:** 1.70 or newer (install via [rustup](https://rustup.rs/)).
- **Ghostscript:** required for conversion. Tested with Ghostscript 10.x, including its ICC profiles.
- **Java (for the Java library):** JDK 11 or newer and Maven 3.8+.

## Third-Party Dependencies and Licensing

This project does **not** bundle or redistribute Ghostscript. The converter invokes a separately installed Ghostscript executable as an external process; no Ghostscript code is linked into this project's libraries, CLI, or JAR.

Ghostscript is distributed by Artifex Software under the GNU Affero General Public License v3 (AGPL-3.0) or a commercial license. If you install, redistribute, or offer network access to Ghostscript, you are responsible for complying with Ghostscript's license terms.

The MIT license of this project applies only to this project's own source code and artifacts.

## Building from Source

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

The Java wrapper loads the native FFI library from its classpath resources. On Linux x86-64, build the release library and place it in the resource directory before packaging:

```bash
cargo build --release -p pdfa-ffi
mkdir -p bindings/java/src/main/resources/linux-x86-64
cp target/release/libpdfa_ffi.so bindings/java/src/main/resources/linux-x86-64/

cd bindings/java
mvn test
mvn install
```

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

## Repository Layout

```text
.
├── crates/
│   ├── pdfa-core/         # Backend-agnostic core types, options, and traits
│   ├── pdfa-ghostscript/  # Ghostscript backend implementation
│   ├── pdfa-ffi/          # C ABI, C header, and native library
│   └── pdfa-cli/          # Command-line interface
├── bindings/
│   └── java/              # JNA-based Java wrapper
├── examples/
│   ├── java-basic/        # Runnable Java conversion example
│   └── java-integration/  # Java integration test project
└── .github/workflows/     # CI workflows
```

## Contributing

Contributions are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening an issue or pull request. All participants are expected to follow the [Code of Conduct](CODE_OF_CONDUCT.md).

To report a security vulnerability, follow [SECURITY.md](SECURITY.md) instead of opening a public issue.

## License

This project is licensed under the MIT License. See [LICENSE](LICENSE).

Third-party runtime dependencies, including Ghostscript, remain under their own licenses; see [Third-Party Dependencies and Licensing](#third-party-dependencies-and-licensing).

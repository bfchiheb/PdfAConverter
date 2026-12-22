# PDF/A Converter

A pure-Java library for converting PDF files to PDF/A-1b, PDF/A-2b, and PDF/A-3b
using an externally installed Ghostscript executable. The library also reads PDF
metadata and basic document information with Apache PDFBox.

> **Release status:** `0.1.0` is the legacy Rust/JNA implementation. The
> pure-Java `0.2.0-SNAPSHOT` line is under development in this repository.

## Features

- File-based and in-memory PDF-to-PDF/A conversion.
- PDF/A-1b, PDF/A-2b, and PDF/A-3b output through Ghostscript.
- Reliable Java launcher using `ProcessBuilder`; no shell and no native library.
- Ghostscript discovery through `GS_PATH`, an explicit path, `PATH`, and common
  installation locations.
- Validated Gray, RGB, and CMYK ICC profiles with matching Ghostscript color
  conversion strategy and output-intent metadata.
- Explicit image downsampling configuration; disabled by default.
- Document metadata support (`title`, `author`, `subject`, `creator`).
- Atomic output replacement with staged temporary files and safe path checks.
- Process timeouts and bounded stdout/stderr capture.
- PDF metadata and page-count extraction using Apache PDFBox.
- Optional Spring Boot 4 starter.
- Independent PDF/A conformance verification with veraPDF in CI.

Conversion correctness is verified against a representative fixture corpus with
veraPDF. The library does **not** bundle a runtime validator and does not certify
arbitrary output as PDF/A conformant. The `InfoResult.pdfALevel()` value is the
level declared by XMP metadata, not a validation result.

## Requirements

- **Runtime:** Java 11 or newer for `pdfa-converter`; Java 17 or newer for the
  Spring Boot starter.
- **Build:** JDK 25 and Maven 3.8+.
- **Ghostscript:** required for conversion and normally available as `gs` on
  `PATH` or `gswin64c.exe` on Windows. Tested with Ghostscript 10.x.
- **ICC profile:** a valid sRGB profile is auto-detected from Ghostscript/common
  installation paths, or configure one explicitly.

Ghostscript is not bundled by this project. See the licensing section below.

## Installation

The pure-Java `0.2.0` release is not yet published. Build and install the local
snapshot:

```bash
mvn -f bindings/java/pom.xml clean install
```

```xml
<dependency>
    <groupId>tn.technes</groupId>
    <artifactId>pdfa-converter</artifactId>
    <version>0.2.0-SNAPSHOT</version>
</dependency>
```

Spring Boot starter:

```xml
<dependency>
    <groupId>tn.technes</groupId>
    <artifactId>pdfa-converter-spring-boot-starter</artifactId>
    <version>0.2.0-SNAPSHOT</version>
</dependency>
```

## Java usage

```java
import tn.technes.pdfaconverter.ConversionResult;
import tn.technes.pdfaconverter.PdfAConverter;
import tn.technes.pdfaconverter.PdfAException;
import tn.technes.pdfaconverter.PdfALevel;

import java.nio.file.Path;
import java.time.Duration;

public class Example {
    public static void main(String[] args) {
        try (PdfAConverter converter = PdfAConverter.builder()
                .level(PdfALevel.PDFA_2B)
                .embedFonts(true)
                .compress(true)
                .downsampleImages(false)
                .title("Annual Report")
                .timeout(Duration.ofSeconds(60))
                .build()) {

            ConversionResult result = converter.convert(
                Path.of("input.pdf"), Path.of("output.pdf"));
            System.out.println("Converted: " + result.outputPath());
        } catch (PdfAException e) {
            System.err.println("Conversion failed: " + e.getMessage());
        }
    }
}
```

In-memory conversion:

```java
byte[] input = java.nio.file.Files.readAllBytes(Path.of("input.pdf"));
try (PdfAConverter converter = PdfAConverter.builder()
        .level(PdfALevel.PDFA_3B)
        .build()) {
    byte[] output = converter.convert(input).data();
}
```

### Conversion options

| Builder option | Default | Description |
|---|---|---|
| `level(PdfALevel)` | `PDFA_2B` | Target PDF/A level: `1b`, `2b`, or `3b` are supported by Ghostscript |
| `embedFonts(boolean)` | `true` | Pass explicit `EmbedAllFonts` setting |
| `compress(boolean)` | `true` | Enable page/image compression; does not change resolution |
| `downsampleImages(boolean)` | `false` | Downsample color, grayscale, and monochrome images |
| `imageDpi(int)` | `150` | Downsampling resolution, accepted range 36–2400 |
| `colorProfile(String)` | auto-detect | Validated ICC profile path; Gray, RGB, and CMYK supported |
| `ghostscriptPath(Path)` | auto-detect | Explicit Ghostscript executable |
| `title/author/subject/creator` | unset | Document metadata |
| `timeout(Duration)` | 60 seconds | Maximum Ghostscript execution time |

Image downsampling is disabled by default to avoid silent quality loss in
archival output. When enabled, the configured DPI applies to color, grayscale,
and monochrome images.

### Error handling and output behavior

- Null arguments throw `NullPointerException`; operations after `close()` throw
  `IllegalStateException`; conversion/info failures throw `PdfAException`.
- Independent operations on one converter may run concurrently. `close()` is
  idempotent and waits for active operations.
- Ghostscript is always invoked directly with an argument list; no shell is
  used.
- Conversion output is written to a temporary file in the destination directory
  and atomically replaces the target only after a non-empty successful
  conversion. A failed conversion leaves an existing output file unchanged.
- Input and output must refer to different files.
- Blob conversion stages files in a private temporary directory that is removed
  on success and failure.
- Ghostscript output capture is bounded and execution is terminated on timeout.

## PDF information

`PdfAConverter.info(Path)` uses Apache PDFBox to return page count, encryption
status, Info dictionary metadata, XMP fallback for title/author/subject, and the
declared PDF/A level from XMP `pdfaid` metadata.

```java
InfoResult info = converter.info(Path.of("document.pdf"));
int pages = info.pages();
PdfALevel declaredLevel = info.pdfALevel(); // declared metadata, not validation
```

## Spring Boot 4 starter

See [`bindings/spring-boot-starter/README.md`](bindings/spring-boot-starter/README.md).

The starter registers one `PdfAConverter` bean unless the application defines
its own. Spring Boot dependencies are `provided`, so the consuming application's
BOM controls runtime versions.

## Building and testing

```bash
# Core unit tests and local install
mvn -f bindings/java/pom.xml clean install

# Integration tests (requires Ghostscript)
mvn -f examples/java-integration/pom.xml test

# Starter tests
mvn -f bindings/spring-boot-starter/pom.xml test

# Spring Boot example
mvn -f examples/spring-boot-basic/pom.xml spring-boot:run \
  -Dspring-boot.run.arguments="../java-integration/src/test/resources/dev-example.pdf /tmp/out.pdf"
```

Conformance tests use veraPDF through its Java API in a non-published test
module. veraPDF is a test-scoped dependency only and never enters the runtime
artifacts:

```bash
mvn -f bindings/java/pom.xml install -DskipTests
mvn -f conformance-tests/pom.xml test
```

CI also tests the library on Java 11, 17, 21, and 25, and the starter against
Spring Boot 4.0.x, 4.1.x, and 4.2.x.

## Repository layout

```text
bindings/
  java/                    # Pure-Java pdfa-converter library
  spring-boot-starter/     # Spring Boot 4 auto-configuration
conformance-tests/         # Non-published veraPDF conformance tests
examples/
  java-basic/              # Runnable Java example
  java-integration/        # Integration tests and PDF fixtures
  spring-boot-basic/       # Runnable starter example
```

## Third-party dependencies and licensing

This project is MIT licensed. See [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

- **Ghostscript** is an external process, not bundled or linked. It is
  distributed by Artifex under AGPL-3.0 or a commercial license. Users are
  responsible for installing and licensing it appropriately.
- **Apache PDFBox** is an Apache-2.0 runtime dependency of `pdfa-converter`.
- **veraPDF** is GPLv3+/MPLv2+, used only as a test dependency in the
  non-published `conformance-tests` module.

## Releasing

Releases are tag-driven through `.github/workflows/release.yml`. See
[RELEASING.md](RELEASING.md). Security reports should follow
[SECURITY.md](SECURITY.md).

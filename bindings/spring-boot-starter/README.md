# PDF/A Converter Spring Boot Starter

Spring Boot 3 auto-configuration for the `pdfa-converter` Java library.

## Requirements

- Java 17 or newer (Spring Boot 3 requirement)
- Spring Boot 3.x
- The core `pdfa-converter` library (`0.1.0-SNAPSHOT`)
- Ghostscript installed on `PATH` or configured with `pdfaconverter.ghostscript-path`
- Native libraries bundled by the core JAR for Linux x86-64/ARM64, macOS Intel/Apple Silicon, and Windows x86-64

The core `pdfa-converter` artifact remains Spring-free and Java 11 compatible.
This starter targets Spring Boot 3 applications.

## Dependency

```xml
<dependency>
    <groupId>tn.technes</groupId>
    <artifactId>pdfa-converter-spring-boot-starter</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

## Configuration

All properties use the `pdfaconverter.` prefix and support Spring Boot relaxed binding,
including kebab-case, camelCase, and environment variables such as
`PDFACONVERTER_LEVEL` or `PDFACONVERTER_GHOSTSCRIPT_PATH`.

```properties
pdfaconverter.level=2b
pdfaconverter.embed-fonts=true
pdfaconverter.compress=true
pdfaconverter.color-profile=/usr/share/ghostscript/iccprofiles/srgb.icc
pdfaconverter.ghostscript-path=/usr/bin/gs
pdfaconverter.title=Annual Report
pdfaconverter.author=Example Corp
pdfaconverter.subject=Archive
pdfaconverter.creator=Report Generator
```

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

## Usage

The starter registers one `PdfAConverter` bean unless the application defines
its own:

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

The bean is created by `PdfAConverterAutoConfiguration` and registered in
`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`.
Spring invokes the converter's `close()` method when the application context
shuts down.

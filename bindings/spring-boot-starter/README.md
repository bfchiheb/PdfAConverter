# PDF/A Converter Spring Boot Starter

Spring Boot 4 auto-configuration for the pure-Java `pdfa-converter` library.

## Requirements

- Java 17 or newer (Spring Boot 4 requirement)
- Spring Boot 4.x
- The core `pdfa-converter` artifact
- Ghostscript installed on `PATH`, configured through `GS_PATH`, or supplied with
  `pdfaconverter.ghostscript-path`

The core `pdfa-converter` artifact remains Spring-free and Java 11 compatible.
The released `0.1.0` starter is the previous Spring Boot 3 line.

### Spring Boot 4 compatibility

The starter is built against Spring Boot `4.2.1`. CI consumes the built starter
with the latest patch releases of Spring Boot `4.0.x`, `4.1.x`, and `4.2.x`.

Compatibility testing is separate from security support: the starter does not
override the consuming application's Spring Boot BOM. Applications on older
Spring Boot lines must upgrade Spring Boot to obtain upstream security fixes.

## Dependency

The pure-Java `0.2.0` starter is currently available from this repository as
`0.2.0-SNAPSHOT`:

```xml
<dependency>
    <groupId>tn.technes</groupId>
    <artifactId>pdfa-converter-spring-boot-starter</artifactId>
    <version>0.2.0-SNAPSHOT</version>
</dependency>
```

Spring Boot dependencies are `provided`, so the consuming application's Spring
Boot parent or BOM controls runtime versions.

## Configuration

All properties use the `pdfaconverter.` prefix and support Spring Boot relaxed binding,
including kebab-case, camelCase, and environment variables such as
`PDFACONVERTER_LEVEL` or `PDFACONVERTER_GHOSTSCRIPT_PATH`.

```properties
pdfaconverter.level=2b
pdfaconverter.embed-fonts=true
pdfaconverter.compress=true
# Optional image downsampling; disabled by default.
# pdfaconverter.downsample-images=true
# pdfaconverter.image-dpi=150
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
| `pdfaconverter.compress` | `true` | Enable page-content and image compression; does not change resolution |
| `pdfaconverter.downsample-images` | `false` | Downsample color, grayscale, and monochrome images |
| `pdfaconverter.image-dpi` | `150` | Resolution in DPI used when downsampling is enabled (36–2400) |
| `pdfaconverter.color-profile` | auto-detect | Validated ICC profile path; Gray, RGB, and CMYK supported |
| `pdfaconverter.ghostscript-path` | auto-detect | Explicit Ghostscript executable path |
| `pdfaconverter.title` | unset | Document title metadata |
| `pdfaconverter.author` | unset | Document author metadata |
| `pdfaconverter.subject` | unset | Document subject metadata |
| `pdfaconverter.creator` | unset | Document creator metadata |

Color profiles are validated before conversion. The Ghostscript color-conversion
strategy and output-intent component count follow the profile's color space;
malformed or unsupported profiles fail with a configuration error.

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

Conversion does not require native Java access flags on Java 24+ because the
implementation is pure Java and invokes Ghostscript as an external process.

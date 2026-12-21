# PDF/A Converter Spring Boot Starter

Spring Boot 4 auto-configuration for the `pdfa-converter` Java library.

## Requirements

- Java 17 or newer (tested with 17, 21, and 25; Spring Boot 4 requirement)
- Spring Boot 4.x
- The core `pdfa-converter` library (`0.2.0-SNAPSHOT` in this repository)
- Ghostscript installed on `PATH` or configured with `pdfaconverter.ghostscript-path`
- Native libraries bundled by the core JAR for Linux x86-64/ARM64, macOS Intel/Apple Silicon, and Windows x86-64

The core `pdfa-converter` artifact remains Spring-free and Java 11 compatible.
This starter targets Spring Boot 4 applications. The released `0.1.0` starter is
the previous Spring Boot 3 line and should be used only with Spring Boot 3.

### Spring Boot 4 compatibility

The starter is built against Spring Boot `4.2.1`. CI also consumes
the built starter with the latest patch releases of Spring Boot `4.0.x`, `4.1.x`,
and `4.2.x` to verify backward compatibility.

Compatibility testing is separate from security support: the starter does not
override the consuming application's Spring Boot BOM. Applications on older
Spring Boot lines receive that line's Spring Framework version and must upgrade
Spring Boot to obtain upstream security fixes.

## Dependency

The Spring Boot 4 starter is part of the upcoming `0.2.0` release and is currently
available from this repository as `0.2.0-SNAPSHOT`:

```xml
<dependency>
    <groupId>tn.technes</groupId>
    <artifactId>pdfa-converter-spring-boot-starter</artifactId>
    <version>0.2.0-SNAPSHOT</version>
</dependency>
```

Spring Boot dependencies are `provided`, so the consuming application's Spring
Boot parent or BOM controls the runtime versions.

### Native access on JDK 24+

The core library uses JNA to load its native library. On JDK 24 and later, launch
the application with `--enable-native-access=ALL-UNNAMED`; for executable JARs,
add `Enable-Native-Access: ALL-UNNAMED` to the manifest. The Spring Boot example
configures both automatically. The option is recognized on JDK 17+, so the same
launch configuration works across JDK 17–25; JDK 11–23 do not require it.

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

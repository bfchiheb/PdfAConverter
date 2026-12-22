# Contributing to PDF/A Converter

Thank you for your interest in contributing.

## Code of Conduct

By participating in this project, you agree to abide by the
[Code of Conduct](CODE_OF_CONDUCT.md).

## Licensing

This project is licensed under the MIT License. By submitting a contribution,
you agree that it is licensed under the same terms unless explicitly stated
otherwise. Do not add runtime dependencies without documenting their licenses
in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Workflow

- `develop` is the integration branch; `main` contains stable releases.
- Create a focused branch for each change and open a pull request against
  `develop`.
- Keep pull requests scoped to one concern.
- Do not commit build outputs (`target/`), IDE metadata, or generated PDFs
  unless they are intentional test fixtures.

## Development setup

Prerequisites:

- JDK 25 for building (artifacts target Java 11 for the core and Java 17 for the
  starter)
- Maven 3.8+
- Ghostscript 10.x on `PATH` (its ICC profiles are needed for conversion)

Build and test:

```bash
mvn -B -f bindings/java/pom.xml clean install
mvn -B -f examples/java-integration/pom.xml test
mvn -B -f bindings/spring-boot-starter/pom.xml test
mvn -B -f conformance-tests/pom.xml test
```

## Guidelines

- Keep the Java library pure Java; do not add JNA/JNI or bundle native code.
- Never invoke Ghostscript through a shell; pass argument lists to
  `ProcessBuilder`.
- Preserve existing output files on conversion failure.
- Pass explicit true/false values to Ghostscript rather than relying on defaults.
- Validate ICC profiles and derive color-conversion behavior from the profile.
- Use PDFBox for PDF parsing rather than expanding the hand-written XML/PDF
  parsing surface.
- Keep veraPDF test-only and out of published artifacts.
- Add tests for new behavior and bug fixes.
- Document public APIs and update the changelog for user-visible changes.
- Follow conventional commit messages without scope suffixes unless needed.

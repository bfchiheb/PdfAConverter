# Third-Party Notices

PDF/A Converter itself is distributed under the MIT License. The following
third-party components are used at runtime or during testing.

## Runtime dependency

### Apache PDFBox

- Component: `org.apache.pdfbox:pdfbox` (with transitive FontBox, PDFBox IO and
  Commons Logging dependencies)
- License: Apache License 2.0
- Usage: parsing PDF metadata, page counts and XMP in `pdfa-converter`

## Test-only dependency

### veraPDF

- Component: `org.verapdf:validation-model-jakarta` and its transitive
  dependencies
- License: GNU General Public License v3.0 or later / Mozilla Public License
  2.0 or later (dual-licensed)
- Usage: PDF/A conformance verification in the non-published
  `conformance-tests` module only. veraPDF is never included in the runtime
  classpath or deployed artifacts.
- The CI conformance environment also installs the `icc-profiles-free` package
  to supply Gray and CMYK profile fixtures; those profiles are not redistributed
  with this project.

## External runtime executable

### Ghostscript

- License: GNU AGPL v3 or commercial license from Artifex
- Usage: Ghostscript is not bundled, linked, or redistributed by this project.
  It is installed separately by the user and invoked as an external process.
  Users are responsible for complying with Ghostscript's license terms.

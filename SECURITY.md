# Security Policy

## Supported Versions

| Version | Supported |
| --- | --- |
| 0.2.x | Current pure-Java release; security fixes are applied on `develop` and released from supported lines |
| 0.1.x | Legacy Rust/JNA release; no longer actively maintained |

## Reporting a Vulnerability

Please do not report security vulnerabilities through public issues or pull
requests. Use GitHub's private vulnerability reporting:

https://github.com/bfchiheb/PdfAConverter/security/advisories/new

Include a description, reproduction steps, affected version/commit, Java and
Ghostscript versions, and any suggested mitigation. Please allow time for
investigation and a fix before public disclosure.

## Processing untrusted PDFs

Conversion invokes Ghostscript, which processes untrusted PDF input. The library
applies process timeouts, bounded output capture, direct argument execution, and
atomic output publication, but production services should also apply operating
system resource limits or sandboxing around the Ghostscript process.

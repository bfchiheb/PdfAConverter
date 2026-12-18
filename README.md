# PDF/A Converter

A cross-language PDF/A conversion library with a Rust core, Ghostscript backend, and Java package published to Maven Central.

## Repository Layout

```
pdfa/
├── crates/
│   ├── pdfa-core/       # Core API (backend-agnostic)
│   ├── pdfa-ghostscript/ # Ghostscript backend implementation
│   ├── pdfa-ffi/        # C-compatible FFI layer
│   └── pdfa-cli/        # Command-line interface
├── bindings/
│   └── java/            # JNA-based Java wrapper
├── examples/
│   └── java-integration/ # Java integration tests
└── .github/
```

## Milestones

- [x] Milestone 1: Project Bootstrap (Cargo workspace, crates created)
- [ ] Milestone 2: Core API (backend-independent API)
- [ ] Milestone 3: Ghostscript Backend
- [ ] Milestone 4: CLI
- [ ] Milestone 5: Testing
- [ ] Milestone 6: FFI Layer
- [ ] Milestone 7: Java Binding
- [ ] Milestone 8: Packaging
- [ ] Milestone 9: Validation
- [ ] Milestone 10: CI
- [ ] Milestone 11: Future Extensions

## Development

### Prerequisites

- Rust 1.70+ (install via [rustup](https://rustup.rs/))
- Ghostscript (for conversion)

### Building

```bash
cargo build --all
```

### Testing

```bash
cargo test --all
```

### Running the CLI

```bash
cargo run --package pdfa-cli -- convert -i input.pdf -o output.pdfa
cargo run --package pdfa-cli -- validate -i input.pdf
cargo run --package pdfa-cli -- info -i input.pdf
```

## License

MIT OR Apache-2.0
use criterion::{Criterion, criterion_group, criterion_main};

fn bench_build_args(c: &mut Criterion) {
    use pdfa_core::types::PdfALevel;
    use pdfa_ghostscript::args::build_convert_args;

    let input = std::path::Path::new("/tmp/test.pdf");
    let output = std::path::Path::new("/tmp/test.pdfa");

    c.bench_function("build_convert_args_pdfa2b", |b| {
        b.iter(|| {
            build_convert_args(input, output, PdfALevel::PdfA2b, true, false, None)
        })
    });

    c.bench_function("build_convert_args_pdfa3u_compressed", |b| {
        b.iter(|| {
            build_convert_args(
                input, output,
                PdfALevel::PdfA3u, true, true,
                Some("sRGB.icc"),
            )
        })
    });
}

fn bench_gs_error_parsing(c: &mut Criterion) {
    use pdfa_ghostscript::gs_errors::parse_stderr;

    let stderr = "\
GPL Ghostscript 10.02.0 (2024-05-02)
Copyright (C) 2024 Artifex Software, Inc.
Error: /typecheck in --run--
Operand stack:
WARNING: Missing glyph for char 0x20
Failed to open file
";

    c.bench_function("parse_gs_stderr", |b| {
        b.iter(|| parse_stderr(stderr))
    });
}

fn bench_platform_gs_search(c: &mut Criterion) {
    use pdfa_ghostscript::platform::find_ghostscript;

    c.bench_function("find_ghostscript", |b| {
        b.iter(|| {
            let _ = find_ghostscript();
        })
    });
}

criterion_group!(benches, bench_build_args, bench_gs_error_parsing, bench_platform_gs_search);
criterion_main!(benches);
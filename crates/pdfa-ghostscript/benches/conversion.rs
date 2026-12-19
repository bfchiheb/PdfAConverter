use criterion::{criterion_group, criterion_main, Criterion};

fn bench_build_args(c: &mut Criterion) {
    use pdfa_core::options::ConversionOptions;
    use pdfa_core::types::PdfALevel;
    use pdfa_ghostscript::args::build_convert_args;

    let input = std::path::Path::new("/tmp/test.pdf");
    let output = std::path::Path::new("/tmp/test.pdfa");
    let icc = std::path::Path::new("/tmp/srgb.icc");
    let prefix = std::path::Path::new("/tmp/prefix.ps");
    let options_2b = ConversionOptions::builder().level(PdfALevel::PdfA2b).compress(false).build();
    let options_3u = ConversionOptions::builder().level(PdfALevel::PdfA3u).compress(true).build();

    c.bench_function("build_convert_args_pdfa2b", |b| {
        b.iter(|| build_convert_args(input, output, &options_2b, icc, prefix))
    });

    c.bench_function("build_convert_args_pdfa3u_compressed", |b| {
        b.iter(|| build_convert_args(input, output, &options_3u, icc, prefix))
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

    c.bench_function("parse_gs_stderr", |b| b.iter(|| parse_stderr(stderr)));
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

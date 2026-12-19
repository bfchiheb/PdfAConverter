mod common;

use pdfa_core::{ConversionOptions, Converter, PdfAError, PdfALevel};
use pdfa_ghostscript::GhostscriptConverter;

fn minimal_pdf_bytes() -> Vec<u8> {
    let dir = tempfile::tempdir().expect("temp dir");
    let path = dir.path().join("input.pdf");
    common::create_minimal_pdf(&path);
    std::fs::read(&path).expect("read minimal PDF")
}

#[test]
fn test_convert_bytes_minimal_pdf() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let input = minimal_pdf_bytes();
    let options = ConversionOptions::builder()
        .level(PdfALevel::PdfA2b)
        .title("Blob Document")
        .author("Blob Author")
        .compress(false)
        .build();
    let converter = GhostscriptConverter::new(options);

    let blob = converter.convert_bytes(&input).expect("blob conversion");
    assert!(blob.data.starts_with(b"%PDF-"), "output should be a PDF");
    assert!(blob.data.windows(5).any(|window| window == b"%%EOF"));

    let doc = lopdf::Document::load_mem(&blob.data).expect("parse converted PDF");
    assert_eq!(doc.get_pages().len(), 1);
    let catalog = doc.catalog().expect("catalog");
    assert!(catalog.get(b"OutputIntents").is_ok(), "output intent missing");

    let dir = tempfile::tempdir().expect("temp dir");
    let output = dir.path().join("converted.pdf");
    std::fs::write(&output, &blob.data).expect("write converted bytes");
    let info = converter.info(&output).expect("info");
    assert_eq!(info.title.as_deref(), Some("Blob Document"));
    assert_eq!(info.author.as_deref(), Some("Blob Author"));
    assert_eq!(info.pdf_a_level, Some(PdfALevel::PdfA2b));
}

#[test]
fn test_convert_bytes_rejects_empty_and_invalid_input() {
    let converter = GhostscriptConverter::new(ConversionOptions::default());

    let empty = converter.convert_bytes(b"").unwrap_err();
    assert!(matches!(empty, PdfAError::InvalidPdf(_)), "unexpected error: {empty}");

    let invalid = converter.convert_bytes(b"not a pdf").unwrap_err();
    assert!(matches!(invalid, PdfAError::InvalidPdf(_)), "unexpected error: {invalid}");
}

#[test]
fn test_convert_bytes_propagates_backend_error() {
    let input = minimal_pdf_bytes();
    let converter = GhostscriptConverter::new(ConversionOptions::default())
        .with_ghostscript_path("/nonexistent/path/to/gs");

    let error = converter.convert_bytes(&input).unwrap_err();
    assert!(matches!(error, PdfAError::BackendNotFound(_)), "unexpected error: {error}");
}

#[test]
fn test_convert_bytes_rejects_unsupported_level() {
    let input = minimal_pdf_bytes();
    let options = ConversionOptions::builder().level(PdfALevel::PdfA2u).build();
    let converter = GhostscriptConverter::new(options);

    let error = converter.convert_bytes(&input).unwrap_err();
    assert!(matches!(error, PdfAError::Configuration(_)), "unexpected error: {error}");
}

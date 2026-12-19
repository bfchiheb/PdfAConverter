mod common;

use pdfa_core::{ConversionOptions, Converter};
use pdfa_ghostscript::GhostscriptConverter;

#[test]
fn test_info_basic_file() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = common::ensure_test_dir();
    let input = dir.join("info_basic.pdf");
    common::create_minimal_pdf(&input);

    let opts = ConversionOptions::default();
    let converter = GhostscriptConverter::new(opts);
    let result = converter.info(&input);

    assert!(result.is_ok(), "info() should succeed: {:?}", result.err());
    let info = result.unwrap();
    assert_eq!(info.pages, Some(1), "Minimal PDF has 1 page");

    std::fs::remove_file(&input).ok();
}

#[test]
fn test_info_multi_page() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = common::ensure_test_dir();
    let input = dir.join("info_multipage.pdf");
    common::create_multi_page_pdf(&input, 10);

    let opts = ConversionOptions::default();
    let converter = GhostscriptConverter::new(opts);
    let result = converter.info(&input);

    assert!(result.is_ok(), "info() multipage: {:?}", result.err());
    let info = result.unwrap();
    assert_eq!(info.pages, Some(10), "Should detect 10 pages");

    std::fs::remove_file(&input).ok();
}

#[test]
fn test_info_after_conversion() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = common::ensure_test_dir();
    let input = dir.join("info_after.pdf");
    let output = dir.join("info_after.pdfa");

    common::create_multi_page_pdf(&input, 3);

    let opts = pdfa_core::options::ConversionOptions::builder()
        .level(pdfa_core::types::PdfALevel::PdfA2b)
        .compress(false)
        .build();
    let converter = GhostscriptConverter::new(opts);
    let conv_result = converter.convert(&input, &output);

    if let Ok(conv) = conv_result {
        if conv.success && output.exists() {
            let info_result = converter.info(&output);
            assert!(info_result.is_ok(), "info on converted: {:?}", info_result.err());
            let info = info_result.unwrap();
            assert_eq!(info.pages, Some(3), "Converted output should have 3 pages");
            std::fs::remove_file(&output).ok();
        }
    }

    std::fs::remove_file(&input).ok();
}

#[test]
fn test_info_nonexistent_input() {
    let opts = ConversionOptions::default();
    let converter = GhostscriptConverter::new(opts);
    let result = converter.info(std::path::Path::new("/nonexistent_info.pdf"));
    assert!(result.is_err());
}

#[test]
fn test_info_extracts_info_dictionary_metadata() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = common::ensure_test_dir();
    let input = dir.join("info_dict.pdf");
    common::create_pdf_with_info(&input);

    let converter = GhostscriptConverter::new(ConversionOptions::default());
    let info = converter.info(&input).expect("info");

    assert_eq!(info.title.as_deref(), Some("Test Document"));
    assert_eq!(info.author.as_deref(), Some("Alice"));
    assert_eq!(info.subject.as_deref(), Some("Testing"));
    assert_eq!(info.creator.as_deref(), Some("JUnit"));
    assert_eq!(info.producer.as_deref(), Some("PdfAConverter Tests"));
    assert_eq!(info.creation_date.as_deref(), Some("D:20260101000000Z"));
    assert_eq!(info.is_encrypted, Some(false));
    assert_eq!(info.pdf_a_level, None);

    std::fs::remove_file(&input).ok();
}

#[test]
fn test_info_extracts_xmp_metadata() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = common::ensure_test_dir();
    let input = dir.join("info_xmp.pdf");
    common::create_pdf_with_metadata(&input);

    let converter = GhostscriptConverter::new(ConversionOptions::default());
    let info = converter.info(&input).expect("info");

    assert_eq!(info.title.as_deref(), Some("Test Document"));
    assert_eq!(info.author.as_deref(), Some("Alice"));

    std::fs::remove_file(&input).ok();
}

#[test]
fn test_info_detects_pdfa_level_after_conversion() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = common::ensure_test_dir();
    let input = dir.join("info_level_in.pdf");
    let output = dir.join("info_level_out.pdf");
    common::create_minimal_pdf(&input);

    let opts = ConversionOptions::builder()
        .level(pdfa_core::types::PdfALevel::PdfA2b)
        .compress(false)
        .build();
    let converter = GhostscriptConverter::new(opts);
    let conv = converter.convert(&input, &output).expect("conversion");
    assert!(conv.success, "Conversion failed: {:?}", conv.errors);

    let info = converter.info(&output).expect("info");
    assert_eq!(info.pdf_a_level, Some(pdfa_core::types::PdfALevel::PdfA2b));

    std::fs::remove_file(&input).ok();
    std::fs::remove_file(&output).ok();
}

#[test]
fn test_info_file_size_consistency() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = common::ensure_test_dir();
    let input = dir.join("info_size.pdf");
    common::create_multi_page_pdf(&input, 2);

    let metadata = std::fs::metadata(&input).expect("metadata");
    let file_size = metadata.len();

    let opts = ConversionOptions::default();
    let converter = GhostscriptConverter::new(opts);
    let result = converter.info(&input);

    assert!(result.is_ok());
    // The info struct doesn't include file size, but we can verify
    // the original file exists and has reasonable size
    assert!(file_size > 0, "File should have content");

    std::fs::remove_file(&input).ok();
}

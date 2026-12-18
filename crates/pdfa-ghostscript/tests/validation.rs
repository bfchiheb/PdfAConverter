mod common;

use pdfa_core::types::PdfALevel;
use pdfa_core::{ConversionOptions, Converter};
use pdfa_ghostscript::GhostscriptConverter;

#[test]
fn test_validate_converted_output() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = common::ensure_test_dir();
    let input = dir.join("val_input.pdf");
    let output = dir.join("val_output.pdfa");

    common::create_minimal_pdf(&input);

    // First convert to PDF/A-2b
    let opts = ConversionOptions::builder()
        .level(PdfALevel::PdfA2b)
        .compress(false)
        .build();
    let converter = GhostscriptConverter::new(opts);
    let conv_result = converter.convert(&input, &output);

    if let Ok(conv) = conv_result {
        if conv.success && output.exists() {
            // Now validate the output
            let val_opts = ConversionOptions::builder()
                .level(PdfALevel::PdfA2b)
                .build();
            let validator = GhostscriptConverter::new(val_opts);
            let val_result = validator.validate(&output);

            assert!(val_result.is_ok(), "Validation: {:?}", val_result.err());
            let val = val_result.unwrap();
            assert!(val.valid, "PDF/A-2b output should be valid PDF/A-2b");
        }
    }

    std::fs::remove_file(&input).ok();
    std::fs::remove_file(&output).ok();
}

#[test]
fn test_validate_rejects_invalid_pdf() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = common::ensure_test_dir();
    let input = dir.join("val_invalid.pdf");

    // Write a non-PDF file
    std::fs::write(&input, b"This is not a PDF file").ok();

    let opts = ConversionOptions::builder()
        .level(PdfALevel::PdfA2b)
        .build();
    let converter = GhostscriptConverter::new(opts);
    let result = converter.validate(&input);

    // Non-PDF file should fail validation or return an error
    match result {
        Ok(val) => assert!(!val.valid, "Non-PDF should not be valid"),
        Err(_) => {} // Error is also acceptable
    }

    std::fs::remove_file(&input).ok();
}

#[test]
fn test_validate_minimal_pdf() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = common::ensure_test_dir();
    let input = dir.join("val_minimal.pdf");
    common::create_minimal_pdf(&input);

    // A minimal PDF without any PDF/A marking should fail PDF/A-2b validation
    let opts = ConversionOptions::builder()
        .level(PdfALevel::PdfA2b)
        .build();
    let converter = GhostscriptConverter::new(opts);
    let result = converter.validate(&input);

    match result {
        Ok(val) => {
            assert!(!val.valid, "Minimal PDF should not be PDF/A-2b");
            assert_eq!(val.pdf_a_level, Some(PdfALevel::PdfA2b));
        }
        Err(_) => {} // Error is acceptable too
    }

    std::fs::remove_file(&input).ok();
}

#[test]
fn test_validate_at_different_levels() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = common::ensure_test_dir();
    let input = dir.join("val_levels.pdf");
    let output = dir.join("val_levels_output.pdfa");
    common::create_minimal_pdf(&input);

    // Convert to PDF/A-2b first
    let opts = ConversionOptions::builder()
        .level(PdfALevel::PdfA2b)
        .compress(false)
        .build();
    let converter = GhostscriptConverter::new(opts);
    if let Ok(conv) = converter.convert(&input, &output) {
        if conv.success && output.exists() {
            // Validate at different levels
            for level in &[PdfALevel::PdfA1b, PdfALevel::PdfA2b, PdfALevel::PdfA3b] {
                let val_opts = ConversionOptions::builder().level(*level).build();
                let validator = GhostscriptConverter::new(val_opts);
                let result = validator.validate(&output);
                assert!(result.is_ok(), "Validation at {:?}: {:?}", level, result.err());
            }
            std::fs::remove_file(&output).ok();
        }
    }

    std::fs::remove_file(&input).ok();
}

#[test]
fn test_validate_nonexistent_input() {
    let opts = ConversionOptions::default();
    let converter = GhostscriptConverter::new(opts);
    let result = converter.validate(std::path::Path::new("/nonexistent_val.pdf"));
    assert!(result.is_err());
}
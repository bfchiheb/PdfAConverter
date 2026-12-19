mod common;

use pdfa_core::types::PdfALevel;
use pdfa_core::{ConversionOptions, Converter};
use pdfa_ghostscript::GhostscriptConverter;

#[test]
fn test_convert_minimal_pdfa2b() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = common::ensure_test_dir();
    let input = dir.join("conv_minimal.pdf");
    let output = dir.join("conv_minimal.pdfa");

    common::create_minimal_pdf(&input);

    let opts = ConversionOptions::builder()
        .level(PdfALevel::PdfA2b)
        .embed_fonts(true)
        .compress(false)
        .build();

    let converter = GhostscriptConverter::new(opts);
    let result = converter.convert(&input, &output);

    assert!(result.is_ok(), "Conversion: {:?}", result.err());
    let conv = result.unwrap();
    assert!(conv.success);
    assert!(output.exists(), "Output file should exist");

    let info = converter.info(&output);
    assert!(info.is_ok());

    std::fs::remove_file(&input).ok();
    std::fs::remove_file(&output).ok();
}

#[test]
fn test_convert_with_metadata() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = common::ensure_test_dir();
    let input = dir.join("conv_meta_in.pdf");
    let output = dir.join("conv_meta_out.pdfa");

    common::create_pdf_with_metadata(&input);

    let opts = ConversionOptions::builder()
        .level(PdfALevel::PdfA2b)
        .title("Test Title")
        .author("Test Author")
        .build();

    let converter = GhostscriptConverter::new(opts);
    let result = converter.convert(&input, &output);

    assert!(result.is_ok(), "Conversion with metadata: {:?}", result.err());
    assert!(output.exists());

    std::fs::remove_file(&input).ok();
    std::fs::remove_file(&output).ok();
}

#[test]
fn test_convert_multi_page() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = common::ensure_test_dir();
    let input = dir.join("conv_multipage.pdf");
    let output = dir.join("conv_multipage.pdfa");

    common::create_multi_page_pdf(&input, 5);

    let opts = ConversionOptions::default();
    let converter = GhostscriptConverter::new(opts);
    let result = converter.convert(&input, &output);

    assert!(result.is_ok(), "Multi-page conversion: {:?}", result.err());
    assert!(output.exists());

    // Check output has 5 pages
    let info = converter.info(&output);
    if let Ok(info) = info {
        assert_eq!(info.pages, Some(5), "Output should have 5 pages");
    }

    std::fs::remove_file(&input).ok();
    std::fs::remove_file(&output).ok();
}

#[test]
fn test_convert_all_basic_levels() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let levels = [PdfALevel::PdfA1b, PdfALevel::PdfA2b, PdfALevel::PdfA3b];

    let dir = common::ensure_test_dir();
    let input = dir.join("conv_levels.pdf");
    common::create_minimal_pdf(&input);

    for level in &levels {
        let output = dir.join(format!("conv_{level:?}.pdfa"));
        let opts = ConversionOptions::builder().level(*level).compress(false).build();
        let converter = GhostscriptConverter::new(opts);
        let result = converter.convert(&input, &output);

        assert!(result.is_ok(), "Conversion to {:?} failed: {:?}", level, result.err());
        assert!(output.exists(), "Output missing for {:?}", level);
        std::fs::remove_file(&output).ok();
    }

    std::fs::remove_file(&input).ok();
}

#[test]
fn test_convert_rejects_truncated_input() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = common::ensure_test_dir();
    let input = dir.join("conv_truncated.pdf");
    let output = dir.join("conv_truncated.pdfa");

    // Write a truncated PDF (no xref table)
    std::fs::write(&input, b"%PDF-1.4\n1 0 obj\n<< /Type /Catalog >>\nendobj\n%%EOF").ok();

    let opts = ConversionOptions::default();
    let converter = GhostscriptConverter::new(opts);
    let result = converter.convert(&input, &output);

    // Should fail or return unsuccessful
    if let Ok(conv) = result {
        assert!(!conv.success, "Truncated PDF should not convert successfully");
    }

    std::fs::remove_file(&input).ok();
    std::fs::remove_file(&output).ok();
}

#[test]
fn test_convert_with_color_profile() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = common::ensure_test_dir();
    let input = dir.join("conv_profile.pdf");
    let output = dir.join("conv_profile.pdfa");

    common::create_minimal_pdf(&input);

    let profile = "/usr/share/ghostscript/iccprofiles/srgb.icc";
    let opts = ConversionOptions::builder().level(PdfALevel::PdfA2b).color_profile(profile).build();

    let converter = GhostscriptConverter::new(opts);
    let result = converter.convert(&input, &output);

    if std::path::Path::new(profile).exists() {
        assert!(result.is_ok(), "Conversion with ICC profile: {:?}", result.err());
        assert!(output.exists());
    } else {
        // Profile doesn't exist, so conversion may fail - that's okay
        eprintln!("ICC profile not found at {}, skipping profile assertion", profile);
    }

    std::fs::remove_file(&input).ok();
    std::fs::remove_file(&output).ok();
}

#[test]
fn test_convert_compress_flag() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = common::ensure_test_dir();
    let input = dir.join("conv_compress.pdf");
    let output_compressed = dir.join("conv_compressed.pdfa");
    let output_uncompressed = dir.join("conv_uncompressed.pdfa");

    common::create_multi_page_pdf(&input, 3);

    // Convert with compression
    let opts_comp = ConversionOptions::builder().level(PdfALevel::PdfA2b).compress(true).build();
    let result = GhostscriptConverter::new(opts_comp).convert(&input, &output_compressed);
    assert!(result.is_ok(), "Compressed conversion: {:?}", result.err());

    // Convert without compression
    let opts_uncomp = ConversionOptions::builder().level(PdfALevel::PdfA2b).compress(false).build();
    let result = GhostscriptConverter::new(opts_uncomp).convert(&input, &output_uncompressed);
    assert!(result.is_ok(), "Uncompressed conversion: {:?}", result.err());

    // Both should exist
    assert!(output_compressed.exists());
    assert!(output_uncompressed.exists());

    std::fs::remove_file(&input).ok();
    std::fs::remove_file(&output_compressed).ok();
    std::fs::remove_file(&output_uncompressed).ok();
}

#[test]
fn test_converted_outputs_contain_output_intent_and_pdfa_marker() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = common::ensure_test_dir();
    let input = dir.join("output_intent_input.pdf");
    common::create_minimal_pdf(&input);

    for level in [PdfALevel::PdfA1b, PdfALevel::PdfA2b, PdfALevel::PdfA3b] {
        let output = dir.join(format!("output_intent_{level:?}.pdf"));
        let opts = ConversionOptions::builder().level(level).compress(false).build();
        let converter = GhostscriptConverter::new(opts);
        let result = converter.convert(&input, &output).expect("conversion");
        assert!(result.success, "Conversion failed for {level:?}: {:?}", result.errors);

        let doc = lopdf::Document::load(&output).expect("load output PDF");
        let catalog = doc.catalog().expect("catalog");
        let output_intents = catalog.get(b"OutputIntents").expect("OutputIntents entry");
        let (_, intents) = doc.dereference(output_intents).expect("dereference OutputIntents");
        let first = intents.as_array().expect("OutputIntents array").first().expect("first intent");
        let (_, intent) = doc.dereference(first).expect("dereference intent");
        let intent = intent.as_dict().expect("intent dictionary");
        assert_eq!(
            intent.get(b"S").expect("intent S entry").as_name().expect("intent S name"),
            b"GTS_PDFA1",
            "Output intent subtype mismatch for {level:?}"
        );

        let info = converter.info(&output).expect("info");
        assert_eq!(info.pdf_a_level, Some(level));

        std::fs::remove_file(&output).ok();
    }

    std::fs::remove_file(&input).ok();
}

#[test]
fn test_convert_applies_metadata_options() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = common::ensure_test_dir();
    let input = dir.join("conv_options_meta_in.pdf");
    let output = dir.join("conv_options_meta_out.pdf");
    common::create_minimal_pdf(&input);

    let opts = ConversionOptions::builder()
        .level(PdfALevel::PdfA2b)
        .title("Test Document")
        .author("Alice")
        .subject("Testing")
        .creator("JUnit")
        .compress(false)
        .build();
    let converter = GhostscriptConverter::new(opts);
    let result = converter.convert(&input, &output).expect("conversion");
    assert!(result.success, "Conversion failed: {:?}", result.errors);

    let info = converter.info(&output).expect("info");
    assert_eq!(info.title.as_deref(), Some("Test Document"));
    assert_eq!(info.author.as_deref(), Some("Alice"));
    assert_eq!(info.subject.as_deref(), Some("Testing"));
    assert_eq!(info.creator.as_deref(), Some("JUnit"));
    assert_eq!(info.pdf_a_level, Some(PdfALevel::PdfA2b));

    std::fs::remove_file(&input).ok();
    std::fs::remove_file(&output).ok();
}

#[test]
fn test_convert_rejects_unsupported_a_and_u_levels() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = common::ensure_test_dir();
    let input = dir.join("conv_unsupported_in.pdf");
    let output = dir.join("conv_unsupported_out.pdf");
    common::create_minimal_pdf(&input);

    for level in [
        PdfALevel::PdfA1a,
        PdfALevel::PdfA2a,
        PdfALevel::PdfA2u,
        PdfALevel::PdfA3a,
        PdfALevel::PdfA3u,
    ] {
        let opts = ConversionOptions::builder().level(level).build();
        let converter = GhostscriptConverter::new(opts);
        let result = converter.convert(&input, &output);
        assert!(result.is_err(), "Expected unsupported-level error for {level:?}");
    }

    std::fs::remove_file(&input).ok();
    std::fs::remove_file(&output).ok();
}

mod common;

use pdfa_core::{ConversionOptions, Converter};
use pdfa_ghostscript::GhostscriptConverter;

#[test]
fn test_gs_version() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }
    let output = std::process::Command::new("gs")
        .arg("--version")
        .output()
        .expect("gs --version");
    assert!(output.status.success());
    let version = String::from_utf8_lossy(&output.stdout);
    assert!(!version.trim().is_empty());
}

#[test]
fn test_gs_auto_detection() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }
    let dir = common::ensure_test_dir();
    let input = dir.join("auto_detect.pdf");
    common::create_minimal_pdf(&input);

    let opts = ConversionOptions::default();
    let converter = GhostscriptConverter::new(opts);
    let result = converter.info(&input);
    std::fs::remove_file(&input).ok();

    assert!(result.is_ok(), "GS should be auto-detected: {:?}", result.err());
}

#[test]
fn test_gs_explicit_path() {
    if !common::gs_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }
    let dir = common::ensure_test_dir();
    let input = dir.join("explicit_path.pdf");
    common::create_minimal_pdf(&input);

    let opts = ConversionOptions::default();
    let converter = GhostscriptConverter::new(opts).with_ghostscript_path("/usr/bin/gs");
    let result = converter.info(&input);
    std::fs::remove_file(&input).ok();

    assert!(result.is_ok(), "Explicit GS path: {:?}", result.err());
}

#[test]
fn test_converter_creation() {
    let opts = ConversionOptions::default();
    let c = GhostscriptConverter::new(opts);
    assert!(c.ghostscript_path().is_none());
}

#[test]
fn test_converter_with_explicit_path() {
    let opts = ConversionOptions::default();
    let c = GhostscriptConverter::new(opts).with_ghostscript_path("/usr/bin/gs");
    assert_eq!(c.ghostscript_path(), Some(&std::path::PathBuf::from("/usr/bin/gs")));
}

#[test]
fn test_convert_rejects_missing_input() {
    let opts = ConversionOptions::default();
    let c = GhostscriptConverter::new(opts);
    let result = c.convert(
        std::path::Path::new("/nonexistent/input.pdf"),
        std::path::Path::new("/tmp/out.pdf"),
    );
    assert!(result.is_err());
}

#[test]
fn test_validate_rejects_missing_input() {
    let opts = ConversionOptions::default();
    let c = GhostscriptConverter::new(opts);
    let result = c.validate(std::path::Path::new("/nonexistent/input.pdf"));
    assert!(result.is_err());
}

#[test]
fn test_info_rejects_missing_input() {
    let opts = ConversionOptions::default();
    let c = GhostscriptConverter::new(opts);
    let result = c.info(std::path::Path::new("/nonexistent/input.pdf"));
    assert!(result.is_err());
}

#[test]
fn test_convert_rejects_missing_output_dir() {
    let dir = common::ensure_test_dir();
    let input = dir.join("missing_outdir.pdf");
    common::create_minimal_pdf(&input);

    let opts = ConversionOptions::default();
    let c = GhostscriptConverter::new(opts);
    let result = c.convert(&input, std::path::Path::new("/nonexistent_dir_98765/output.pdfa"));

    std::fs::remove_file(&input).ok();

    assert!(result.is_err());
}
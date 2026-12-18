#![cfg(test)]

use clap::Parser;
use pdfa_cli::Cli;

#[test]
fn test_convert_help() {
    let err = Cli::try_parse_from(["pdfa", "convert", "--help"]);
    assert!(err.is_err()); // --help exits with 0 but returns error in try_parse
}

#[test]
fn test_validate_help() {
    let err = Cli::try_parse_from(["pdfa", "validate", "--help"]);
    assert!(err.is_err());
}

#[test]
fn test_info_help() {
    let err = Cli::try_parse_from(["pdfa", "info", "--help"]);
    assert!(err.is_err());
}

#[test]
fn test_parse_convert_minimal() {
    let cli =
        Cli::try_parse_from(["pdfa", "convert", "-i", "/tmp/input.pdf", "-o", "/tmp/output.pdfa"])
            .expect("minimal convert should parse");

    match &cli.command {
        pdfa_cli::Commands::Convert { input, output, level, .. } => {
            assert_eq!(input.to_string_lossy(), "/tmp/input.pdf");
            assert_eq!(output.to_string_lossy(), "/tmp/output.pdfa");
            assert_eq!(*level, pdfa_cli::PdfALevelCli::B2);
        }
        _ => panic!("expected Convert command"),
    }
}

#[test]
fn test_parse_convert_with_level() {
    let cli = Cli::try_parse_from([
        "pdfa",
        "convert",
        "-i",
        "/tmp/in.pdf",
        "-o",
        "/tmp/out.pdfa",
        "-l",
        "3b",
    ])
    .expect("convert with level should parse");

    match &cli.command {
        pdfa_cli::Commands::Convert { level, .. } => {
            assert_eq!(*level, pdfa_cli::PdfALevelCli::B3);
        }
        _ => panic!("expected Convert command"),
    }
}

#[test]
fn test_parse_convert_with_options() {
    let cli = Cli::try_parse_from([
        "pdfa",
        "convert",
        "-i",
        "/tmp/in.pdf",
        "-o",
        "/tmp/out.pdfa",
        "--validate",
        "--embed-fonts",
        "false",
        "--compress",
        "true",
        "--title",
        "My Doc",
        "--author",
        "Alice",
        "--color-profile",
        "sRGB.icc",
    ])
    .expect("convert with options should parse");

    match &cli.command {
        pdfa_cli::Commands::Convert {
            validate,
            embed_fonts,
            compress,
            title,
            author,
            color_profile,
            ..
        } => {
            assert!(validate);
            assert_eq!(embed_fonts, &Some(false));
            assert_eq!(compress, &Some(true));
            assert_eq!(title.as_deref(), Some("My Doc"));
            assert_eq!(author.as_deref(), Some("Alice"));
            assert_eq!(color_profile.as_deref(), Some("sRGB.icc"));
        }
        _ => panic!("expected Convert command"),
    }
}

#[test]
fn test_parse_validate_minimal() {
    let cli = Cli::try_parse_from(["pdfa", "validate", "-i", "/tmp/test.pdf"])
        .expect("validate should parse");

    match &cli.command {
        pdfa_cli::Commands::Validate { input, level, .. } => {
            assert_eq!(input.to_string_lossy(), "/tmp/test.pdf");
            assert_eq!(*level, pdfa_cli::PdfALevelCli::B2);
        }
        _ => panic!("expected Validate command"),
    }
}

#[test]
fn test_parse_validate_with_level() {
    let cli = Cli::try_parse_from(["pdfa", "validate", "-i", "/tmp/test.pdf", "-l", "1b"])
        .expect("validate with level should parse");

    match &cli.command {
        pdfa_cli::Commands::Validate { level, .. } => {
            assert_eq!(*level, pdfa_cli::PdfALevelCli::B1);
        }
        _ => panic!("expected Validate command"),
    }
}

#[test]
fn test_parse_info_minimal() {
    let cli =
        Cli::try_parse_from(["pdfa", "info", "-i", "/tmp/doc.pdf"]).expect("info should parse");

    match &cli.command {
        pdfa_cli::Commands::Info { input, .. } => {
            assert_eq!(input.to_string_lossy(), "/tmp/doc.pdf");
        }
        _ => panic!("expected Info command"),
    }
}

#[test]
fn test_parse_missing_required_args() {
    let result = Cli::try_parse_from(["pdfa", "convert"]);
    assert!(result.is_err(), "convert without args should fail");
}

#[test]
fn test_parse_invalid_level() {
    let result = Cli::try_parse_from([
        "pdfa",
        "convert",
        "-i",
        "/tmp/in.pdf",
        "-o",
        "/tmp/out.pdfa",
        "-l",
        "invalid",
    ]);
    assert!(result.is_err(), "invalid level should fail");
}

#[test]
fn test_parse_all_valid_levels() {
    for level in &["1b", "1a", "2b", "2a", "2u", "3b", "3a", "3u"] {
        let cli = Cli::try_parse_from([
            "pdfa",
            "convert",
            "-i",
            "/tmp/in.pdf",
            "-o",
            "/tmp/out.pdfa",
            "-l",
            level,
        ]);
        assert!(cli.is_ok(), "Level {} should be valid", level);
    }
}

#[test]
fn test_parse_ghostscript_path() {
    let cli = Cli::try_parse_from([
        "pdfa",
        "convert",
        "-i",
        "/tmp/in.pdf",
        "-o",
        "/tmp/out.pdfa",
        "--ghostscript-path",
        "/opt/gs/bin/gs",
    ])
    .expect("ghostscript-path should parse");

    match &cli.command {
        pdfa_cli::Commands::Convert { ghostscript_path, .. } => {
            assert_eq!(
                ghostscript_path.as_ref().map(|p| p.to_string_lossy().to_string()),
                Some("/opt/gs/bin/gs".into())
            );
        }
        _ => panic!("expected Convert command"),
    }
}

#[test]
fn test_parse_info_with_ghostscript_path() {
    let cli = Cli::try_parse_from([
        "pdfa",
        "info",
        "-i",
        "/tmp/doc.pdf",
        "--ghostscript-path",
        "/usr/bin/gs",
    ])
    .expect("info with ghostscript-path should parse");

    match &cli.command {
        pdfa_cli::Commands::Info { input, ghostscript_path } => {
            assert_eq!(input.to_string_lossy(), "/tmp/doc.pdf");
            assert_eq!(
                ghostscript_path.as_ref().map(|p| p.to_string_lossy().to_string()),
                Some("/usr/bin/gs".into())
            );
        }
        _ => panic!("expected Info command"),
    }
}

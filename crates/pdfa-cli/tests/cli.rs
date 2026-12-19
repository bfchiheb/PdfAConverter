use clap::Parser;
use pdfa_cli::Cli;
use std::path::{Path, PathBuf};
use std::process::Command;

fn parse(args: &[&str]) -> Cli {
    Cli::try_parse_from(args).expect("arguments should parse")
}

fn write_minimal_pdf(path: &Path) {
    let objects = [
        "<< /Type /Catalog /Pages 2 0 R >>",
        "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
        "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] >>",
    ];
    let mut pdf = String::from("%PDF-1.4\n");
    let mut offsets = Vec::new();
    for (index, body) in objects.iter().enumerate() {
        offsets.push(pdf.len());
        pdf.push_str(&format!("{} 0 obj\n{}\nendobj\n", index + 1, body));
    }
    let xref_offset = pdf.len();
    pdf.push_str(&format!("xref\n0 {}\n", objects.len() + 1));
    pdf.push_str("0000000000 65535 f \n");
    for offset in offsets {
        pdf.push_str(&format!("{offset:010} 00000 n \n"));
    }
    pdf.push_str(&format!(
        "trailer\n<< /Size {} /Root 1 0 R >>\nstartxref\n{xref_offset}\n%%EOF\n",
        objects.len() + 1
    ));
    std::fs::write(path, pdf).expect("write minimal PDF");
}

fn ghostscript_available() -> bool {
    Command::new("gs")
        .arg("--version")
        .output()
        .map(|output| output.status.success())
        .unwrap_or(false)
}

fn find_ghostscript() -> Option<PathBuf> {
    if let Ok(path) = std::env::var("GS_PATH") {
        let path = PathBuf::from(path);
        if path.is_file() {
            return Some(path);
        }
    }
    let path_env = std::env::var_os("PATH")?;
    for dir in std::env::split_paths(&path_env) {
        for name in ["gs", "gswin64c", "gswin64c.exe", "gswin32c.exe"] {
            let candidate = dir.join(name);
            if candidate.is_file() {
                return Some(candidate);
            }
        }
    }
    None
}

#[test]
fn test_convert_help() {
    let output = Command::new(env!("CARGO_BIN_EXE_pdfa"))
        .args(["convert", "--help"])
        .output()
        .expect("run convert --help");
    assert!(output.status.success());
    let stdout = String::from_utf8_lossy(&output.stdout);
    assert!(stdout.contains("Convert a PDF file to PDF/A"), "{stdout}");
    assert!(stdout.contains("--title"), "{stdout}");
    assert!(stdout.contains("--ghostscript-path"), "{stdout}");
    assert!(
        stdout.contains("1b, 2b, 3b") || stdout.contains("1b,2b,3b") || stdout.contains("3b"),
        "{stdout}"
    );
}

#[test]
fn test_info_help() {
    let output = Command::new(env!("CARGO_BIN_EXE_pdfa"))
        .args(["info", "--help"])
        .output()
        .expect("run info --help");
    assert!(output.status.success());
    let stdout = String::from_utf8_lossy(&output.stdout);
    assert!(stdout.contains("Show PDF metadata"), "{stdout}");
    assert!(!stdout.contains("--ghostscript-path"), "{stdout}");
}

#[test]
fn test_parse_convert_minimal() {
    let cli = parse(&["pdfa", "convert", "-i", "/tmp/input.pdf", "-o", "/tmp/output.pdfa"]);

    match &cli.command {
        pdfa_cli::Commands::Convert(args) => {
            assert_eq!(args.input.to_string_lossy(), "/tmp/input.pdf");
            assert_eq!(args.output.to_string_lossy(), "/tmp/output.pdfa");
            assert_eq!(args.level, pdfa_cli::PdfALevelCli::B2);
        }
        _ => panic!("expected Convert command"),
    }
}

#[test]
fn test_parse_convert_with_level() {
    let cli = parse(&["pdfa", "convert", "-i", "/tmp/in.pdf", "-o", "/tmp/out.pdfa", "-l", "3b"]);

    match &cli.command {
        pdfa_cli::Commands::Convert(args) => {
            assert_eq!(args.level, pdfa_cli::PdfALevelCli::B3);
        }
        _ => panic!("expected Convert command"),
    }
}

#[test]
fn test_parse_convert_with_options() {
    let cli = parse(&[
        "pdfa",
        "convert",
        "-i",
        "/tmp/in.pdf",
        "-o",
        "/tmp/out.pdfa",
        "--embed-fonts",
        "false",
        "--compress",
        "true",
        "--color-profile",
        "sRGB.icc",
        "--title",
        "My Doc",
        "--author",
        "Alice",
        "--subject",
        "Testing",
        "--creator",
        "JUnit",
        "--ghostscript-path",
        "/opt/gs/bin/gs",
    ]);

    match &cli.command {
        pdfa_cli::Commands::Convert(args) => {
            assert_eq!(args.embed_fonts, Some(false));
            assert_eq!(args.compress, Some(true));
            assert_eq!(args.title.as_deref(), Some("My Doc"));
            assert_eq!(args.author.as_deref(), Some("Alice"));
            assert_eq!(args.subject.as_deref(), Some("Testing"));
            assert_eq!(args.creator.as_deref(), Some("JUnit"));
            assert_eq!(args.color_profile.as_deref(), Some("sRGB.icc"));
            assert_eq!(
                args.ghostscript_path.as_ref().map(|p| p.to_string_lossy().to_string()),
                Some("/opt/gs/bin/gs".into())
            );
        }
        _ => panic!("expected Convert command"),
    }
}

#[test]
fn test_parse_info_minimal() {
    let cli = parse(&["pdfa", "info", "-i", "/tmp/doc.pdf"]);

    match &cli.command {
        pdfa_cli::Commands::Info(args) => {
            assert_eq!(args.input.to_string_lossy(), "/tmp/doc.pdf");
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
fn test_parse_supported_levels() {
    for level in ["1b", "2b", "3b"] {
        let cli =
            parse(&["pdfa", "convert", "-i", "/tmp/in.pdf", "-o", "/tmp/out.pdfa", "-l", level]);
        match cli.command {
            pdfa_cli::Commands::Convert(args) => {
                let expected = match level {
                    "1b" => pdfa_cli::PdfALevelCli::B1,
                    "2b" => pdfa_cli::PdfALevelCli::B2,
                    "3b" => pdfa_cli::PdfALevelCli::B3,
                    _ => unreachable!(),
                };
                assert_eq!(args.level, expected);
            }
            _ => panic!("expected Convert command"),
        }
    }
}

#[test]
fn test_parse_unsupported_levels_rejected() {
    for level in ["1a", "2a", "2u", "3a", "3u"] {
        let result = Cli::try_parse_from([
            "pdfa",
            "convert",
            "-i",
            "/tmp/in.pdf",
            "-o",
            "/tmp/out.pdfa",
            "-l",
            level,
        ]);
        assert!(result.is_err(), "level {level} should be rejected by the CLI");
    }
}

#[test]
fn test_parse_info_rejects_ghostscript_path() {
    let result = Cli::try_parse_from([
        "pdfa",
        "info",
        "-i",
        "/tmp/doc.pdf",
        "--ghostscript-path",
        "/usr/bin/gs",
    ]);
    assert!(result.is_err(), "info does not accept --ghostscript-path");
}

#[test]
fn test_cli_convert_and_info_roundtrip() {
    if !ghostscript_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = tempfile::tempdir().expect("tempdir");
    let input = dir.path().join("input.pdf");
    let output = dir.path().join("output.pdf");
    write_minimal_pdf(&input);

    let mut convert = Command::new(env!("CARGO_BIN_EXE_pdfa"));
    convert
        .args(["convert", "-i"])
        .arg(&input)
        .arg("-o")
        .arg(&output)
        .args(["--level", "2b", "--title", "CLI Title", "--author", "CLI Author"])
        .args(["--subject", "CLI Subject", "--creator", "CLI Creator"]);
    if let Some(gs) = find_ghostscript() {
        convert.arg("--ghostscript-path").arg(gs);
    }

    let convert_output = convert.output().expect("run convert");
    assert!(
        convert_output.status.success(),
        "convert failed: {}",
        String::from_utf8_lossy(&convert_output.stderr)
    );
    assert!(output.exists(), "output PDF was not created");
    let stdout = String::from_utf8_lossy(&convert_output.stdout);
    assert!(stdout.contains("Converted:"));

    let info_output = Command::new(env!("CARGO_BIN_EXE_pdfa"))
        .args(["info", "-i"])
        .arg(&output)
        .output()
        .expect("run info");
    assert!(
        info_output.status.success(),
        "info failed: {}",
        String::from_utf8_lossy(&info_output.stderr)
    );
    let info_stdout = String::from_utf8_lossy(&info_output.stdout);
    let has_line = |label: &str, value: &str| {
        info_stdout.lines().any(|line| line.starts_with(label) && line.ends_with(value))
    };
    assert!(has_line("Title:", "CLI Title"), "{info_stdout}");
    assert!(has_line("Author:", "CLI Author"), "{info_stdout}");
    assert!(has_line("Subject:", "CLI Subject"), "{info_stdout}");
    assert!(has_line("Creator:", "CLI Creator"), "{info_stdout}");
    assert!(has_line("Pages:", "1"), "{info_stdout}");
    assert!(info_stdout.contains("PDF/A-2b"), "{info_stdout}");
    assert!(has_line("Format:", "PDF"), "{info_stdout}");
}

#[test]
fn test_cli_info_does_not_require_ghostscript() {
    let dir = tempfile::tempdir().expect("tempdir");
    let input = dir.path().join("input.pdf");
    write_minimal_pdf(&input);

    let output = Command::new(env!("CARGO_BIN_EXE_pdfa"))
        .args(["info", "-i"])
        .arg(&input)
        .env("PATH", "")
        .output()
        .expect("run info");
    assert!(output.status.success(), "info failed: {}", String::from_utf8_lossy(&output.stderr));
    let stdout = String::from_utf8_lossy(&output.stdout);
    assert!(
        stdout.lines().any(|line| line.starts_with("Pages:") && line.ends_with('1')),
        "{stdout}"
    );
    assert!(
        stdout.lines().any(|line| line.starts_with("Format:") && line.ends_with("PDF")),
        "{stdout}"
    );
}

#[test]
fn test_cli_convert_missing_input_exit_code() {
    let dir = tempfile::tempdir().expect("tempdir");
    let input = dir.path().join("missing.pdf");
    let output = dir.path().join("output.pdf");

    let result = Command::new(env!("CARGO_BIN_EXE_pdfa"))
        .args(["convert", "-i"])
        .arg(&input)
        .arg("-o")
        .arg(&output)
        .output()
        .expect("run convert");
    assert_eq!(result.status.code(), Some(1));
    let stderr = String::from_utf8_lossy(&result.stderr);
    assert!(stderr.contains("Input file does not exist"), "{stderr}");
}

#[test]
fn test_cli_unsupported_level_exit_code() {
    let result = Command::new(env!("CARGO_BIN_EXE_pdfa"))
        .args(["convert", "-i", "/tmp/in.pdf", "-o", "/tmp/out.pdf", "-l", "2u"])
        .output()
        .expect("run convert");
    assert_eq!(result.status.code(), Some(2));
    let stderr = String::from_utf8_lossy(&result.stderr);
    assert!(stderr.contains("2u") || stderr.contains("possible values"), "{stderr}");
}

#[test]
fn test_cli_invalid_ghostscript_path_exit_code() {
    if !ghostscript_available() {
        eprintln!("Skipping: Ghostscript not installed");
        return;
    }

    let dir = tempfile::tempdir().expect("tempdir");
    let input = dir.path().join("input.pdf");
    let output = dir.path().join("output.pdf");
    write_minimal_pdf(&input);

    let result = Command::new(env!("CARGO_BIN_EXE_pdfa"))
        .args(["convert", "-i"])
        .arg(&input)
        .arg("-o")
        .arg(&output)
        .args(["--ghostscript-path"])
        .arg(dir.path().join("missing-gs"))
        .output()
        .expect("run convert");
    assert_eq!(result.status.code(), Some(1));
    let stderr = String::from_utf8_lossy(&result.stderr);
    assert!(stderr.to_lowercase().contains("ghostscript"), "{stderr}");
}

#[test]
fn test_cli_info_invalid_pdf_exit_code() {
    let dir = tempfile::tempdir().expect("tempdir");
    let input = dir.path().join("not-a-pdf.txt");
    std::fs::write(&input, b"not a pdf").expect("write invalid input");

    let result = Command::new(env!("CARGO_BIN_EXE_pdfa"))
        .args(["info", "-i"])
        .arg(&input)
        .output()
        .expect("run info");
    assert_eq!(result.status.code(), Some(1));
    let stderr = String::from_utf8_lossy(&result.stderr);
    assert!(stderr.contains("Error:"), "{stderr}");
}

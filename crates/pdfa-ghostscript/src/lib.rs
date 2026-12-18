//! Ghostscript backend for PDF/A conversion.
//!
//! Implements the `Converter` trait by delegating to the system's
//! Ghostscript executable.

pub mod args;
pub mod gs_errors;
pub mod platform;

use std::path::{Path, PathBuf};

use pdfa_core::{
    error::{PdfAError, Result},
    options::ConversionOptions,
    types::{ConversionResult, PdfInfo, ValidationResult},
    Converter,
};

/// A PDF/A converter backed by Ghostscript.
pub struct GhostscriptConverter {
    options: ConversionOptions,
    ghostscript_path: Option<PathBuf>,
}

impl GhostscriptConverter {
    /// Create a new converter with the given options.
    ///
    /// Ghostscript will be auto-detected on the system `PATH` the first time
    /// it is needed.
    pub fn ghostscript_path(&self) -> Option<&PathBuf> {
        self.ghostscript_path.as_ref()
    }

    pub fn new(options: ConversionOptions) -> Self {
        Self { options, ghostscript_path: None }
    }

    /// Provide an explicit path to the Ghostscript executable.
    pub fn with_ghostscript_path(mut self, path: impl Into<PathBuf>) -> Self {
        self.ghostscript_path = Some(path.into());
        self
    }

    // ── private helpers ──────────────────────────────────────────────

    /// Locate the Ghostscript executable.
    fn resolve_gs(&self) -> Result<PathBuf> {
        // 1. Explicitly configured path
        if let Some(ref path) = self.ghostscript_path {
            if path.exists() {
                return Ok(path.clone());
            }
        }

        // 2. Scan PATH / well-known locations
        platform::find_ghostscript().ok_or_else(|| {
            PdfAError::BackendNotFound(
                "Ghostscript executable not found. Install Ghostscript or provide a path \
                 via `with_ghostscript_path()`."
                    .into(),
            )
        })
    }

    /// Run a Ghostscript command and capture its output.
    fn run_gs(&self, args: &[String]) -> Result<(bool, String, String)> {
        let gs_path = self.resolve_gs()?;

        let mut cmd = std::process::Command::new(&gs_path);
        cmd.args(args);

        log::debug!("Running Ghostscript: {} {}", gs_path.display(), args.join(" "));

        let output = cmd.output().map_err(|e| {
            PdfAError::ExecutionFailed(format!("Failed to launch Ghostscript: {e}"))
        })?;

        let stdout = String::from_utf8_lossy(&output.stdout).to_string();
        let stderr = String::from_utf8_lossy(&output.stderr).to_string();

        let success = output.status.success();

        if !success {
            log::warn!(
                "Ghostscript exited with code {:?}\nstderr: {}",
                output.status.code(),
                stderr
            );
        }

        Ok((success, stdout, stderr))
    }

    /// Parse a Ghostscript command's stderr into per-item errors and warnings.
    fn parse_gs_output(stderr: &str) -> (Vec<String>, Vec<String>) {
        gs_errors::parse_stderr(stderr)
    }

    /// Read a PDF after checking basic file structure (header, `startxref`, `%%EOF`).
    fn read_valid_pdf(path: &Path) -> Result<Vec<u8>> {
        let bytes = std::fs::read(path)?;
        let header = &bytes[..bytes.len().min(1024)];
        let tail = &bytes[bytes.len().saturating_sub(1024)..];

        let has_header = header.windows(5).any(|w| w == b"%PDF-");
        let has_startxref = tail.windows(9).any(|w| w == b"startxref");
        let has_eof = tail.windows(5).any(|w| w == b"%%EOF");

        if !has_header || !has_startxref || !has_eof {
            return Err(PdfAError::InvalidPdf(path.display().to_string()));
        }

        Ok(bytes)
    }

    /// Check for a PDF/A identification entry in the file's XMP metadata.
    ///
    /// This is a lightweight pre-check used until full conformance validation
    /// (for example with veraPDF) is integrated.
    fn has_pdfa_identifier(bytes: &[u8]) -> bool {
        let marker = b"pdfaid:part";
        bytes.windows(marker.len()).any(|w| w == marker)
    }
}

impl Converter for GhostscriptConverter {
    fn convert(&self, input: &Path, output: &Path) -> Result<ConversionResult> {
        if !input.exists() {
            return Err(PdfAError::InputNotFound(input.display().to_string()));
        }

        if let Some(parent) = output.parent() {
            if !parent.exists() {
                return Err(PdfAError::OutputNotWritable(parent.display().to_string()));
            }
        }

        Self::read_valid_pdf(input)?;

        let gs_args = args::build_convert_args(
            input,
            output,
            self.options.level,
            self.options.embed_fonts,
            self.options.compress,
            self.options.color_profile.as_deref(),
        );

        let (success, _stdout, stderr) = self.run_gs(&gs_args)?;

        let (gs_errors, gs_warnings) = Self::parse_gs_output(&stderr);

        if !success {
            let mut errors = gs_errors;
            if errors.is_empty() {
                errors.push("Ghostscript execution failed with no error message".into());
            }
            return Ok(ConversionResult::failure(errors));
        }

        if !output.exists() {
            return Ok(ConversionResult::failure(vec![
                "Ghostscript reported success but the output file was not created".into(),
            ]));
        }

        let mut result = ConversionResult::success(output.to_path_buf());
        result.warnings = gs_warnings;
        Ok(result)
    }

    fn validate(&self, input: &Path) -> Result<ValidationResult> {
        if !input.exists() {
            return Err(PdfAError::InputNotFound(input.display().to_string()));
        }

        let bytes = Self::read_valid_pdf(input)?;
        if !Self::has_pdfa_identifier(&bytes) {
            return Ok(ValidationResult {
                valid: false,
                pdf_a_level: Some(self.options.level),
                errors: vec!["Input does not contain PDF/A identification metadata".into()],
                warnings: Vec::new(),
            });
        }

        let gs_args = args::build_validate_args(input, self.options.level);

        let (success, _stdout, stderr) = self.run_gs(&gs_args)?;

        let (gs_errors, _gs_warnings) = Self::parse_gs_output(&stderr);

        Ok(ValidationResult {
            valid: success,
            pdf_a_level: Some(self.options.level),
            errors: gs_errors,
            warnings: Vec::new(),
        })
    }

    fn info(&self, input: &Path) -> Result<PdfInfo> {
        if !input.exists() {
            return Err(PdfAError::InputNotFound(input.display().to_string()));
        }

        let metadata = std::fs::metadata(input)?;
        let _file_size = metadata.len();

        // Try to extract page count via Ghostscript NODISPLAY mode.
        let info_args = args::build_info_args(input);
        let page_count = match self.run_gs(&info_args) {
            Ok((true, stdout, _stderr)) => stdout.lines().find_map(|line| {
                let trimmed = line.trim();
                trimmed.parse::<usize>().ok()
            }),
            _ => None,
        };

        Ok(PdfInfo {
            title: None,
            author: None,
            subject: None,
            creator: None,
            producer: None,
            creation_date: None,
            pages: page_count,
            is_encrypted: None,
            pdf_a_level: Some(self.options.level),
        })
    }
}

/// Convenience constructor.
///
/// Equivalent to `GhostscriptConverter::new(options)`.
pub fn create_converter(options: ConversionOptions) -> GhostscriptConverter {
    GhostscriptConverter::new(options)
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::path::Path;

    #[test]
    fn test_converter_creation() {
        let opts = ConversionOptions::default();
        let c = GhostscriptConverter::new(opts);
        assert!(c.ghostscript_path.is_none());
    }

    #[test]
    fn test_converter_with_explicit_path() {
        let opts = ConversionOptions::default();
        let c = GhostscriptConverter::new(opts).with_ghostscript_path("/usr/bin/gs");
        assert_eq!(c.ghostscript_path, Some(PathBuf::from("/usr/bin/gs")));
    }

    #[test]
    fn test_resolve_gs_returns_configured_path() {
        let opts = ConversionOptions::default();
        let c = GhostscriptConverter::new(opts).with_ghostscript_path("/usr/bin/gs");
        let resolved = c.resolve_gs();
        // /usr/bin/gs may or may not exist in the test environment, but
        // the method should return the path if it points to an existing file.
        if Path::new("/usr/bin/gs").exists() {
            assert!(resolved.is_ok());
            assert_eq!(resolved.unwrap(), PathBuf::from("/usr/bin/gs"));
        }
    }

    #[test]
    fn test_resolve_gs_rejects_non_existent_path() {
        let opts = ConversionOptions::default();
        let c = GhostscriptConverter::new(opts).with_ghostscript_path("/nonexistent/gs");
        let result = c.resolve_gs();
        // Falls back to auto-detection; may be Ok if GS is on PATH.
        if platform::find_ghostscript().is_some() {
            assert!(result.is_ok());
        } else {
            assert!(result.is_err());
        }
    }

    #[test]
    fn test_convert_rejects_missing_input() {
        let opts = ConversionOptions::default();
        let c = GhostscriptConverter::new(opts);
        let result = c.convert(Path::new("/nonexistent/input.pdf"), Path::new("/tmp/out.pdf"));
        assert!(result.is_err());
        assert!(matches!(result.unwrap_err(), PdfAError::InputNotFound(_)));
    }

    #[test]
    fn test_convert_rejects_missing_output_dir() {
        let opts = ConversionOptions::default();
        let c = GhostscriptConverter::new(opts);

        let temp_dir = std::env::temp_dir();
        let input = temp_dir.join("test_input_gs.pdf");

        // Create a dummy input file
        std::fs::write(&input, b"%PDF-1.4 dummy").ok();

        let result = c.convert(&input, Path::new("/nonexistent_dir_12345/output.pdfa"));

        std::fs::remove_file(&input).ok();

        assert!(result.is_err());
        assert!(matches!(result.unwrap_err(), PdfAError::OutputNotWritable(_)));
    }

    #[test]
    fn test_validate_rejects_missing_input() {
        let opts = ConversionOptions::default();
        let c = GhostscriptConverter::new(opts);
        let result = c.validate(Path::new("/nonexistent/input.pdf"));
        assert!(result.is_err());
        assert!(matches!(result.unwrap_err(), PdfAError::InputNotFound(_)));
    }

    #[test]
    fn test_info_rejects_missing_input() {
        let opts = ConversionOptions::default();
        let c = GhostscriptConverter::new(opts);
        let result = c.info(Path::new("/nonexistent/input.pdf"));
        assert!(result.is_err());
        assert!(matches!(result.unwrap_err(), PdfAError::InputNotFound(_)));
    }

    #[test]
    fn test_info_returns_basic_file_data() {
        let opts = ConversionOptions::default();
        let c = GhostscriptConverter::new(opts);

        let temp_dir = std::env::temp_dir();
        let input = temp_dir.join("test_info_gs.pdf");

        std::fs::write(&input, b"%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n").ok();

        let result = c.info(&input);
        std::fs::remove_file(&input).ok();

        assert!(result.is_ok());
        let info = result.unwrap();
        assert_eq!(info.pdf_a_level, Some(pdfa_core::types::PdfALevel::PdfA2b));
    }
}

//! Ghostscript backend for PDF/A conversion.

pub mod args;
pub mod gs_errors;
pub mod icc;
pub mod metadata;
pub mod platform;

use std::io::Write;
use std::path::{Path, PathBuf};

use pdfa_core::{
    error::{PdfAError, Result},
    options::ConversionOptions,
    types::{ConversionResult, PdfALevel, PdfInfo},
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
    /// Ghostscript is auto-detected when first needed.
    pub fn new(options: ConversionOptions) -> Self {
        Self { options, ghostscript_path: None }
    }

    /// Return the explicitly configured Ghostscript path, if any.
    pub fn ghostscript_path(&self) -> Option<&PathBuf> {
        self.ghostscript_path.as_ref()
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
            if path.is_file() {
                return Ok(path.clone());
            }
            return Err(PdfAError::BackendNotFound(format!(
                "Configured Ghostscript executable not found: {}",
                path.display()
            )));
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
}

impl Converter for GhostscriptConverter {
    fn convert(&self, input: &Path, output: &Path) -> Result<ConversionResult> {
        if !input.exists() {
            return Err(PdfAError::InputNotFound(input.display().to_string()));
        }

        match self.options.level {
            PdfALevel::PdfA1b | PdfALevel::PdfA2b | PdfALevel::PdfA3b => {}
            other => {
                return Err(PdfAError::Configuration(format!(
                    "The Ghostscript backend only supports PDF/A-1b, PDF/A-2b, and PDF/A-3b \
                     (requested {other})"
                )));
            }
        }

        if let Some(parent) = output.parent() {
            if !parent.exists() {
                return Err(PdfAError::OutputNotWritable(parent.display().to_string()));
            }
        }

        Self::read_valid_pdf(input)?;

        let gs_path = self.resolve_gs()?;
        let icc_profile =
            icc::resolve_icc_profile(&gs_path, self.options.color_profile.as_deref())?;
        let components = icc::icc_components(&icc_profile);
        let prefix = args::build_pdfa_prefix(&icc_profile, components);

        let mut prefix_file = tempfile::Builder::new()
            .prefix("pdfa-prefix-")
            .suffix(".ps")
            .tempfile()
            .map_err(PdfAError::Io)?;
        prefix_file.write_all(prefix.as_bytes())?;
        prefix_file.flush()?;
        let prefix_path = prefix_file.into_temp_path();

        let gs_args =
            args::build_convert_args(input, output, &self.options, &icc_profile, &prefix_path);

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

    fn info(&self, input: &Path) -> Result<PdfInfo> {
        if !input.exists() {
            return Err(PdfAError::InputNotFound(input.display().to_string()));
        }

        metadata::read_info(input)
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
        assert!(c.ghostscript_path().is_none());
    }

    #[test]
    fn test_converter_with_explicit_path() {
        let opts = ConversionOptions::default();
        let c = GhostscriptConverter::new(opts).with_ghostscript_path("/usr/bin/gs");
        assert_eq!(c.ghostscript_path(), Some(&PathBuf::from("/usr/bin/gs")));
    }

    #[test]
    fn test_resolve_gs_returns_configured_path() {
        let opts = ConversionOptions::default();
        let c = GhostscriptConverter::new(opts).with_ghostscript_path("/usr/bin/gs");
        let resolved = c.resolve_gs();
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
        assert!(matches!(result, Err(PdfAError::BackendNotFound(_))));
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

        std::fs::write(&input, b"%PDF-1.4 dummy").ok();

        let result = c.convert(&input, Path::new("/nonexistent_dir_12345/output.pdfa"));

        std::fs::remove_file(&input).ok();

        assert!(result.is_err());
        assert!(matches!(result.unwrap_err(), PdfAError::OutputNotWritable(_)));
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
    fn test_info_rejects_malformed_pdf() {
        let opts = ConversionOptions::default();
        let c = GhostscriptConverter::new(opts);

        let temp_dir = std::env::temp_dir();
        let input = temp_dir.join("test_info_gs_malformed.pdf");
        std::fs::write(&input, b"not a pdf").ok();

        let result = c.info(&input);
        std::fs::remove_file(&input).ok();

        assert!(result.is_err());
        assert!(matches!(result.unwrap_err(), PdfAError::InvalidPdf(_)));
    }
}

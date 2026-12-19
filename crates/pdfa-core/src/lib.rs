/// PDF/A conversion library — core API
///
/// This crate defines backend-agnostic types and traits for PDF/A conversion.
/// No Ghostscript or other backend concepts are exposed here.
pub mod error;
pub mod options;
pub mod types;

pub use error::{PdfAError, Result};
pub use options::ConversionOptions;
pub use types::{BlobConversionResult, ConversionResult, PdfALevel, PdfInfo};

/// Backend-agnostic PDF/A converter trait.
///
/// Implementations translate files into PDF/A format using a specific backend
/// (e.g. Ghostscript). Consumers should program against this trait so they
/// remain decoupled from any particular backend.
pub trait Converter: Send + Sync {
    /// Convert a regular PDF to a PDF/A-compliant file.
    ///
    /// Returns a [`ConversionResult`] that indicates success or carries
    /// per-item error/warning messages.
    fn convert(
        &self,
        input: &std::path::Path,
        output: &std::path::Path,
    ) -> Result<ConversionResult>;

    /// Convert an in-memory PDF document to PDF/A bytes.
    ///
    /// The input and output PDFs are staged in a private temporary directory
    /// owned by the library, which is removed when conversion succeeds or
    /// fails. No caller-managed files are required.
    ///
    /// The whole input and output are held in memory; for very large
    /// documents prefer [`Converter::convert`] to stream through files.
    fn convert_bytes(&self, input: &[u8]) -> Result<BlobConversionResult> {
        if input.is_empty() {
            return Err(PdfAError::InvalidPdf("Input PDF data is empty".into()));
        }

        let dir = tempfile::Builder::new().prefix("pdfa-blob-").tempdir()?;
        let input_path = dir.path().join("input.pdf");
        let output_path = dir.path().join("output.pdf");

        std::fs::write(&input_path, input)?;
        let result = self.convert(&input_path, &output_path)?;

        if !result.success {
            let message = if result.errors.is_empty() {
                "Conversion failed".to_string()
            } else {
                result.errors.join("; ")
            };
            return Err(PdfAError::ConversionFailed(message));
        }

        if !output_path.exists() {
            return Err(PdfAError::ConversionFailed(
                "Conversion reported success but no output was produced".into(),
            ));
        }

        let data = std::fs::read(&output_path)?;
        if data.is_empty() {
            return Err(PdfAError::ConversionFailed("Conversion produced an empty output".into()));
        }

        Ok(BlobConversionResult { data, warnings: result.warnings })
    }

    /// Extract metadata from a PDF file.
    fn info(&self, input: &std::path::Path) -> Result<PdfInfo>;
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::path::PathBuf;

    #[test]
    fn test_conversion_options_builder() {
        let opts = ConversionOptions::builder()
            .level(PdfALevel::PdfA2b)
            .embed_fonts(false)
            .compress(true)
            .build();

        assert_eq!(opts.level, PdfALevel::PdfA2b);
        assert!(!opts.embed_fonts);
        assert!(opts.compress);
    }

    #[test]
    fn test_conversion_options_default() {
        let opts = ConversionOptions::default();
        assert_eq!(opts.level, PdfALevel::PdfA2b);
        assert!(opts.embed_fonts);
        assert!(opts.compress);
    }

    #[test]
    fn test_conversion_options_builder_metadata() {
        let opts = ConversionOptions::builder()
            .title("My Doc")
            .author("Alice")
            .subject("Work")
            .creator("MyApp")
            .build();

        assert_eq!(opts.title.as_deref(), Some("My Doc"));
        assert_eq!(opts.author.as_deref(), Some("Alice"));
        assert_eq!(opts.subject.as_deref(), Some("Work"));
        assert_eq!(opts.creator.as_deref(), Some("MyApp"));
    }

    #[test]
    fn test_conversion_options_builder_color_profile() {
        let opts = ConversionOptions::builder().color_profile("sRGB.icc").build();

        assert_eq!(opts.color_profile.as_deref(), Some("sRGB.icc"));
    }

    #[test]
    fn test_conversion_result_success() {
        let out = PathBuf::from("/tmp/out.pdf");
        let r = ConversionResult::success(out.clone());

        assert!(r.success);
        assert_eq!(r.output_path, Some(out));
        assert!(r.warnings.is_empty());
        assert!(r.errors.is_empty());
    }

    #[test]
    fn test_conversion_result_failure() {
        let errs = vec!["err1".into(), "err2".into()];
        let r = ConversionResult::failure(errs.clone());

        assert!(!r.success);
        assert!(r.output_path.is_none());
        assert!(r.warnings.is_empty());
        assert_eq!(r.errors, errs);
    }

    #[test]
    fn test_conversion_result_with_warnings() {
        let mut r = ConversionResult::success(PathBuf::from("/tmp/out.pdf"));
        r.warnings.push("font substituted".into());

        assert!(r.success);
        assert_eq!(r.warnings.len(), 1);
    }

    #[test]
    fn test_pdf_a_level_display() {
        assert_eq!(format!("{}", PdfALevel::PdfA1b), "PDF/A-1b");
        assert_eq!(format!("{}", PdfALevel::PdfA1a), "PDF/A-1a");
        assert_eq!(format!("{}", PdfALevel::PdfA2b), "PDF/A-2b");
        assert_eq!(format!("{}", PdfALevel::PdfA2a), "PDF/A-2a");
        assert_eq!(format!("{}", PdfALevel::PdfA2u), "PDF/A-2u");
        assert_eq!(format!("{}", PdfALevel::PdfA3b), "PDF/A-3b");
        assert_eq!(format!("{}", PdfALevel::PdfA3a), "PDF/A-3a");
        assert_eq!(format!("{}", PdfALevel::PdfA3u), "PDF/A-3u");
    }

    #[test]
    fn test_pdf_a_level_equality() {
        assert_eq!(PdfALevel::PdfA2b, PdfALevel::PdfA2b);
        assert_ne!(PdfALevel::PdfA2b, PdfALevel::PdfA3b);
    }

    #[test]
    fn test_pdf_a_level_serde_roundtrip() {
        let level = PdfALevel::PdfA2b;
        let json = serde_json::to_string(&level).unwrap();
        let deserialized: PdfALevel = serde_json::from_str(&json).unwrap();
        assert_eq!(level, deserialized);
    }

    #[test]
    fn test_conversion_result_serde_roundtrip() {
        let r = ConversionResult::success(PathBuf::from("/tmp/out.pdf"));
        let json = serde_json::to_string(&r).unwrap();
        let deserialized: ConversionResult = serde_json::from_str(&json).unwrap();
        assert_eq!(r.success, deserialized.success);
    }

    #[test]
    fn test_pdf_info_defaults() {
        let info = PdfInfo {
            title: None,
            author: None,
            subject: None,
            creator: None,
            producer: None,
            creation_date: None,
            pages: None,
            is_encrypted: None,
            pdf_a_level: None,
        };

        assert!(info.title.is_none());
        assert!(info.author.is_none());
    }

    #[test]
    fn test_pdf_info_with_values() {
        let info = PdfInfo {
            title: Some("Doc".into()),
            author: Some("Alice".into()),
            pages: Some(10),
            is_encrypted: Some(false),
            ..Default::default()
        };

        assert_eq!(info.title.as_deref(), Some("Doc"));
        assert_eq!(info.pages, Some(10));
    }

    #[test]
    fn test_error_display() {
        let err = PdfAError::ConversionFailed("test".into());
        assert_eq!(format!("{}", err), "Conversion failed: test");

        let err = PdfAError::InputNotFound("missing.pdf".into());
        assert_eq!(format!("{}", err), "Input file not found: missing.pdf");
    }

    #[test]
    fn test_error_from_io() {
        let io_err = std::io::Error::new(std::io::ErrorKind::NotFound, "file not found");
        let pdf_err: PdfAError = io_err.into();
        assert!(matches!(pdf_err, PdfAError::Io(_)));
    }

    #[test]
    fn test_converter_trait_object_send_sync() {
        fn check_send_sync<T: Send + Sync>() {}
        check_send_sync::<Box<dyn Converter>>();
    }

    #[derive(Clone, Copy)]
    enum FakeOutcome {
        Success,
        FailureResult,
        ErrorResult,
        NoOutput,
        EmptyOutput,
    }

    struct FakeConverter {
        outcome: FakeOutcome,
        paths: std::sync::Mutex<Vec<(PathBuf, PathBuf)>>,
    }

    impl FakeConverter {
        fn new(outcome: FakeOutcome) -> Self {
            Self { outcome, paths: std::sync::Mutex::new(Vec::new()) }
        }

        fn recorded_paths(&self) -> Vec<(PathBuf, PathBuf)> {
            self.paths.lock().unwrap().clone()
        }
    }

    impl Converter for FakeConverter {
        fn convert(
            &self,
            input: &std::path::Path,
            output: &std::path::Path,
        ) -> Result<ConversionResult> {
            self.paths.lock().unwrap().push((input.to_path_buf(), output.to_path_buf()));
            assert_eq!(std::fs::read(input).expect("staged input"), b"%PDF-1.4 input");
            match self.outcome {
                FakeOutcome::Success => {
                    std::fs::write(output, b"%PDF-1.7 converted")?;
                    let mut result = ConversionResult::success(output.to_path_buf());
                    result.warnings.push("font substituted".into());
                    Ok(result)
                }
                FakeOutcome::FailureResult => {
                    Ok(ConversionResult::failure(vec!["backend failed".into()]))
                }
                FakeOutcome::ErrorResult => {
                    Err(PdfAError::ExecutionFailed("execution failed".into()))
                }
                FakeOutcome::NoOutput => Ok(ConversionResult::success(output.to_path_buf())),
                FakeOutcome::EmptyOutput => {
                    std::fs::write(output, b"")?;
                    Ok(ConversionResult::success(output.to_path_buf()))
                }
            }
        }

        fn info(&self, _input: &std::path::Path) -> Result<PdfInfo> {
            unreachable!("info is not used by blob conversion tests")
        }
    }

    #[test]
    fn test_convert_bytes_success_and_cleanup() {
        let converter = FakeConverter::new(FakeOutcome::Success);
        let blob = converter.convert_bytes(b"%PDF-1.4 input").expect("blob conversion");

        assert_eq!(blob.data, b"%PDF-1.7 converted");
        assert_eq!(blob.warnings, vec!["font substituted".to_string()]);

        let paths = converter.recorded_paths();
        assert_eq!(paths.len(), 1);
        let (input, output) = &paths[0];
        assert!(!input.exists(), "temporary input must be cleaned up");
        assert!(!output.exists(), "temporary output must be cleaned up");
        assert!(!input.parent().unwrap().exists(), "temporary directory must be removed");
    }

    #[test]
    fn test_convert_bytes_failure_result_cleans_up() {
        let converter = FakeConverter::new(FakeOutcome::FailureResult);
        let err = converter.convert_bytes(b"%PDF-1.4 input").unwrap_err();

        assert!(matches!(err, PdfAError::ConversionFailed(_)), "unexpected error: {err}");
        assert!(err.to_string().contains("backend failed"));

        let (input, output) = converter.recorded_paths().remove(0);
        assert!(!input.exists());
        assert!(!output.exists());
        assert!(!input.parent().unwrap().exists());
    }

    #[test]
    fn test_convert_bytes_backend_error_cleans_up() {
        let converter = FakeConverter::new(FakeOutcome::ErrorResult);
        let err = converter.convert_bytes(b"%PDF-1.4 input").unwrap_err();

        assert!(matches!(err, PdfAError::ExecutionFailed(_)), "unexpected error: {err}");

        let (input, output) = converter.recorded_paths().remove(0);
        assert!(!input.exists());
        assert!(!output.exists());
        assert!(!input.parent().unwrap().exists());
    }

    #[test]
    fn test_convert_bytes_missing_or_empty_output_fails() {
        for outcome in [FakeOutcome::NoOutput, FakeOutcome::EmptyOutput] {
            let converter = FakeConverter::new(outcome);
            let err = converter.convert_bytes(b"%PDF-1.4 input").unwrap_err();
            assert!(matches!(err, PdfAError::ConversionFailed(_)), "unexpected error: {err}");

            let (input, _output) = converter.recorded_paths().remove(0);
            assert!(!input.parent().unwrap().exists());
        }
    }

    #[test]
    fn test_convert_bytes_rejects_empty_input() {
        let converter = FakeConverter::new(FakeOutcome::Success);
        let err = converter.convert_bytes(b"").unwrap_err();

        assert!(matches!(err, PdfAError::InvalidPdf(_)), "unexpected error: {err}");
        assert!(converter.recorded_paths().is_empty());
    }
}

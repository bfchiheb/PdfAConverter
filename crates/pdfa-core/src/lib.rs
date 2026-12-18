/// PDF/A conversion library — core API
///
/// This crate defines backend-agnostic types and traits for PDF/A conversion.
/// No Ghostscript or other backend concepts are exposed here.

pub mod error;
pub mod options;
pub mod types;

pub use error::{PdfAError, Result};
pub use options::ConversionOptions;
pub use types::{ConversionResult, PdfALevel, PdfInfo, ValidationResult};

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

    /// Validate whether `input` already conforms to the configured PDF/A level.
    fn validate(&self, input: &std::path::Path) -> Result<ValidationResult>;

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
            .validate(true)
            .embed_fonts(false)
            .compress(true)
            .build();

        assert_eq!(opts.level, PdfALevel::PdfA2b);
        assert!(opts.validate);
        assert!(!opts.embed_fonts);
        assert!(opts.compress);
    }

    #[test]
    fn test_conversion_options_default() {
        let opts = ConversionOptions::default();
        assert_eq!(opts.level, PdfALevel::PdfA2b);
        assert!(!opts.validate);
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
        let opts = ConversionOptions::builder()
            .color_profile("sRGB.icc")
            .build();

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
    fn test_validation_result() {
        let r = ValidationResult {
            valid: true,
            pdf_a_level: Some(PdfALevel::PdfA2b),
            errors: vec![],
            warnings: vec![],
        };

        assert!(r.valid);
        assert_eq!(r.pdf_a_level, Some(PdfALevel::PdfA2b));
    }

    #[test]
    fn test_validation_result_with_errors() {
        let r = ValidationResult {
            valid: false,
            pdf_a_level: None,
            errors: vec!["missing font".into()],
            warnings: vec![],
        };

        assert!(!r.valid);
        assert_eq!(r.errors.len(), 1);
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
}
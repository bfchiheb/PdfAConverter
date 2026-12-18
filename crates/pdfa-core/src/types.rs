use serde::{Deserialize, Serialize};

/// PDF/A conformance level.
#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum PdfALevel {
    PdfA1b,
    PdfA1a,
    PdfA2b,
    PdfA2a,
    PdfA2u,
    PdfA3b,
    PdfA3a,
    PdfA3u,
}

impl std::fmt::Display for PdfALevel {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        match self {
            PdfALevel::PdfA1b => write!(f, "PDF/A-1b"),
            PdfALevel::PdfA1a => write!(f, "PDF/A-1a"),
            PdfALevel::PdfA2b => write!(f, "PDF/A-2b"),
            PdfALevel::PdfA2a => write!(f, "PDF/A-2a"),
            PdfALevel::PdfA2u => write!(f, "PDF/A-2u"),
            PdfALevel::PdfA3b => write!(f, "PDF/A-3b"),
            PdfALevel::PdfA3a => write!(f, "PDF/A-3a"),
            PdfALevel::PdfA3u => write!(f, "PDF/A-3u"),
        }
    }
}

/// Metadata extracted from a PDF file.
#[derive(Debug, Clone, Serialize, Deserialize, Default)]
pub struct PdfInfo {
    pub title: Option<String>,
    pub author: Option<String>,
    pub subject: Option<String>,
    pub creator: Option<String>,
    pub producer: Option<String>,
    pub creation_date: Option<String>,
    pub pages: Option<usize>,
    pub is_encrypted: Option<bool>,
    pub pdf_a_level: Option<PdfALevel>,
}

/// Outcome of a conversion operation.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ConversionResult {
    pub success: bool,
    pub output_path: Option<std::path::PathBuf>,
    pub warnings: Vec<String>,
    pub errors: Vec<String>,
}

impl ConversionResult {
    /// Create a successful result.
    pub fn success(output_path: std::path::PathBuf) -> Self {
        Self {
            success: true,
            output_path: Some(output_path),
            warnings: Vec::new(),
            errors: Vec::new(),
        }
    }

    /// Create a failed result.
    pub fn failure(errors: Vec<String>) -> Self {
        Self {
            success: false,
            output_path: None,
            warnings: Vec::new(),
            errors,
        }
    }
}

/// Outcome of a validation operation.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ValidationResult {
    pub valid: bool,
    pub pdf_a_level: Option<PdfALevel>,
    pub errors: Vec<String>,
    pub warnings: Vec<String>,
}

impl Default for ValidationResult {
    fn default() -> Self {
        Self {
            valid: false,
            pdf_a_level: None,
            errors: Vec::new(),
            warnings: Vec::new(),
        }
    }
}

impl ValidationResult {
    /// `true` when valid and no errors are present.
    pub fn is_valid(&self) -> bool {
        self.valid && self.errors.is_empty()
    }

    /// `true` when at least one warning was emitted.
    pub fn has_warnings(&self) -> bool {
        !self.warnings.is_empty()
    }
}
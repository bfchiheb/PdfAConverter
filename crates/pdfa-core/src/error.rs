/// Type alias for `Result<T, PdfAError>`.
pub type Result<T> = std::result::Result<T, PdfAError>;

/// Errors that can occur during PDF/A conversion.
#[derive(thiserror::Error, Debug)]
pub enum PdfAError {
    /// The conversion process itself failed.
    #[error("Conversion failed: {0}")]
    ConversionFailed(String),

    /// The validation step reported non-compliance.
    #[error("Validation failed: {0}")]
    ValidationFailed(String),

    /// The configured conversion backend could not be found (e.g. Ghostscript
    /// not installed or not on `PATH`).
    #[error("Backend not found: {0}")]
    BackendNotFound(String),

    /// The input PDF file does not exist or cannot be read.
    #[error("Input file not found: {0}")]
    InputNotFound(String),

    /// The output directory does not exist or is not writable.
    #[error("Output directory not writable: {0}")]
    OutputNotWritable(String),

    /// The backend process failed unexpectedly.
    #[error("Backend execution failed: {0}")]
    ExecutionFailed(String),

    /// The input file is not a valid PDF.
    #[error("Invalid PDF: {0}")]
    InvalidPdf(String),

    /// An I/O error occurred (wraps [`std::io::Error`]).
    #[error("IO error: {0}")]
    Io(#[from] std::io::Error),

    /// A configuration option is invalid or inconsistent.
    #[error("Configuration error: {0}")]
    Configuration(String),
}

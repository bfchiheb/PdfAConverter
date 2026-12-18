use serde::{Deserialize, Serialize};

use crate::types::PdfALevel;

/// Options that control the PDF/A conversion process.
#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ConversionOptions {
    /// Target PDF/A conformance level.
    pub level: PdfALevel,
    /// Run validation after conversion when `true`.
    pub validate: bool,
    /// Embed all fonts in the output when `true`.
    pub embed_fonts: bool,
    /// Compress page content streams when `true`.
    pub compress: bool,
    /// Path to an ICC colour profile.
    pub color_profile: Option<String>,
    /// Document title (written as PDF metadata).
    pub title: Option<String>,
    /// Document author.
    pub author: Option<String>,
    /// Document subject.
    pub subject: Option<String>,
    /// Application that created the document.
    pub creator: Option<String>,
}

impl Default for ConversionOptions {
    fn default() -> Self {
        Self {
            level: PdfALevel::PdfA2b,
            validate: false,
            embed_fonts: true,
            compress: true,
            color_profile: None,
            title: None,
            author: None,
            subject: None,
            creator: None,
        }
    }
}

impl ConversionOptions {
    pub fn builder() -> ConversionOptionsBuilder {
        ConversionOptionsBuilder::default()
    }
}

/// Builder for [`ConversionOptions`].
#[derive(Debug, Clone)]
pub struct ConversionOptionsBuilder {
    options: ConversionOptions,
}

impl Default for ConversionOptionsBuilder {
    fn default() -> Self {
        Self {
            options: ConversionOptions::default(),
        }
    }
}

impl ConversionOptionsBuilder {
    pub fn level(mut self, level: PdfALevel) -> Self {
        self.options.level = level;
        self
    }

    pub fn validate(mut self, validate: bool) -> Self {
        self.options.validate = validate;
        self
    }

    pub fn embed_fonts(mut self, embed_fonts: bool) -> Self {
        self.options.embed_fonts = embed_fonts;
        self
    }

    pub fn compress(mut self, compress: bool) -> Self {
        self.options.compress = compress;
        self
    }

    pub fn color_profile(mut self, color_profile: impl Into<String>) -> Self {
        self.options.color_profile = Some(color_profile.into());
        self
    }

    pub fn title(mut self, title: impl Into<String>) -> Self {
        self.options.title = Some(title.into());
        self
    }

    pub fn author(mut self, author: impl Into<String>) -> Self {
        self.options.author = Some(author.into());
        self
    }

    pub fn subject(mut self, subject: impl Into<String>) -> Self {
        self.options.subject = Some(subject.into());
        self
    }

    pub fn creator(mut self, creator: impl Into<String>) -> Self {
        self.options.creator = Some(creator.into());
        self
    }

    pub fn build(self) -> ConversionOptions {
        self.options
    }
}
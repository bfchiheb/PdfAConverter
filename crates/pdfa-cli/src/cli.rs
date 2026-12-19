use std::path::PathBuf;

use clap::{Args, Parser, Subcommand, ValueEnum};

/// PDF/A conversion and inspection tool.
#[derive(Parser, Debug)]
#[command(name = "pdfa", version, about = "PDF/A conversion and inspection tool")]
pub struct Cli {
    #[command(subcommand)]
    pub command: Commands,
}

#[derive(Subcommand, Debug)]
pub enum Commands {
    /// Convert a PDF file to PDF/A
    Convert(ConvertArgs),
    /// Show PDF metadata and basic file information
    Info(InfoArgs),
}

#[derive(Args, Debug, Clone)]
pub struct ConvertArgs {
    /// Input PDF file
    #[arg(short, long)]
    pub input: PathBuf,

    /// Output PDF/A file
    #[arg(short, long)]
    pub output: PathBuf,

    /// Target PDF/A level
    #[arg(short, long, value_enum, default_value = "2b")]
    pub level: PdfALevelCli,

    /// Embed all fonts (true/false)
    #[arg(long, value_name = "BOOL")]
    pub embed_fonts: Option<bool>,

    /// Compress content streams (true/false)
    #[arg(long, value_name = "BOOL")]
    pub compress: Option<bool>,

    /// Path to an ICC color profile for the PDF/A output intent
    #[arg(long, value_name = "PATH")]
    pub color_profile: Option<String>,

    /// Document title metadata
    #[arg(long)]
    pub title: Option<String>,

    /// Document author metadata
    #[arg(long)]
    pub author: Option<String>,

    /// Document subject metadata
    #[arg(long)]
    pub subject: Option<String>,

    /// Document creator metadata
    #[arg(long)]
    pub creator: Option<String>,

    /// Path to the Ghostscript executable (defaults to auto-detection)
    #[arg(long, value_name = "PATH")]
    pub ghostscript_path: Option<PathBuf>,
}

#[derive(Args, Debug, Clone)]
pub struct InfoArgs {
    /// Input PDF file
    #[arg(short, long)]
    pub input: PathBuf,
}

/// PDF/A conversion levels supported by the Ghostscript backend.
#[derive(Debug, Clone, Copy, PartialEq, Eq, ValueEnum)]
pub enum PdfALevelCli {
    #[clap(name = "1b")]
    B1,
    #[clap(name = "2b")]
    B2,
    #[clap(name = "3b")]
    B3,
}

impl From<PdfALevelCli> for pdfa_core::types::PdfALevel {
    fn from(value: PdfALevelCli) -> Self {
        match value {
            PdfALevelCli::B1 => pdfa_core::types::PdfALevel::PdfA1b,
            PdfALevelCli::B2 => pdfa_core::types::PdfALevel::PdfA2b,
            PdfALevelCli::B3 => pdfa_core::types::PdfALevel::PdfA3b,
        }
    }
}

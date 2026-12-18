use std::path::PathBuf;

use clap::{Parser, Subcommand, ValueEnum};

#[derive(Parser, Debug)]
#[command(name = "pdfa", version, about = "PDF/A conversion tool", long_about = None)]
pub struct Cli {
    #[command(subcommand)]
    pub command: Commands,
}

#[derive(Subcommand, Debug)]
pub enum Commands {
    Convert {
        #[arg(short, long)]
        input: PathBuf,
        #[arg(short, long)]
        output: PathBuf,
        #[arg(short, long, value_enum, default_value = "2b")]
        level: PdfALevelCli,
        #[arg(short, long)]
        validate: bool,
        #[arg(long)]
        embed_fonts: Option<bool>,
        #[arg(long)]
        compress: Option<bool>,
        #[arg(long)]
        color_profile: Option<String>,
        #[arg(long)]
        title: Option<String>,
        #[arg(long)]
        author: Option<String>,
        #[arg(long)]
        subject: Option<String>,
        #[arg(long)]
        creator: Option<String>,
        #[arg(long)]
        ghostscript_path: Option<PathBuf>,
    },
    Validate {
        #[arg(short, long)]
        input: PathBuf,
        #[arg(short, long, value_enum, default_value = "2b")]
        level: PdfALevelCli,
        #[arg(long)]
        ghostscript_path: Option<PathBuf>,
    },
    Info {
        #[arg(short, long)]
        input: PathBuf,
        #[arg(long)]
        ghostscript_path: Option<PathBuf>,
    },
}

#[derive(Debug, Clone, PartialEq, ValueEnum)]
pub enum PdfALevelCli {
    #[clap(name = "1b")]
    B1,
    #[clap(name = "1a")]
    A1,
    #[clap(name = "2b")]
    B2,
    #[clap(name = "2a")]
    A2,
    #[clap(name = "2u")]
    U2,
    #[clap(name = "3b")]
    B3,
    #[clap(name = "3a")]
    A3,
    #[clap(name = "3u")]
    U3,
}

impl From<PdfALevelCli> for pdfa_core::types::PdfALevel {
    fn from(value: PdfALevelCli) -> Self {
        match value {
            PdfALevelCli::B1 => pdfa_core::types::PdfALevel::PdfA1b,
            PdfALevelCli::A1 => pdfa_core::types::PdfALevel::PdfA1a,
            PdfALevelCli::B2 => pdfa_core::types::PdfALevel::PdfA2b,
            PdfALevelCli::A2 => pdfa_core::types::PdfALevel::PdfA2a,
            PdfALevelCli::U2 => pdfa_core::types::PdfALevel::PdfA2u,
            PdfALevelCli::B3 => pdfa_core::types::PdfALevel::PdfA3b,
            PdfALevelCli::A3 => pdfa_core::types::PdfALevel::PdfA3a,
            PdfALevelCli::U3 => pdfa_core::types::PdfALevel::PdfA3u,
        }
    }
}

use anyhow::{Context, Result};
use log::info;
use pdfa_core::types::PdfALevel;
use pdfa_core::{ConversionOptions, Converter};
use pdfa_ghostscript::GhostscriptConverter;

use crate::cli::{ConvertArgs, InfoArgs};

/// Build a Ghostscript converter from CLI conversion arguments.
pub fn build_converter(args: &ConvertArgs) -> GhostscriptConverter {
    let mut builder = ConversionOptions::builder().level(args.level.into());

    if let Some(v) = args.embed_fonts {
        builder = builder.embed_fonts(v);
    }
    if let Some(v) = args.compress {
        builder = builder.compress(v);
    }
    if let Some(ref v) = args.color_profile {
        builder = builder.color_profile(v.clone());
    }
    if let Some(ref v) = args.title {
        builder = builder.title(v.clone());
    }
    if let Some(ref v) = args.author {
        builder = builder.author(v.clone());
    }
    if let Some(ref v) = args.subject {
        builder = builder.subject(v.clone());
    }
    if let Some(ref v) = args.creator {
        builder = builder.creator(v.clone());
    }

    let converter = GhostscriptConverter::new(builder.build());
    match args.ghostscript_path {
        Some(ref path) => converter.with_ghostscript_path(path),
        None => converter,
    }
}

/// Convert a PDF file using CLI arguments.
pub fn run_convert(args: ConvertArgs) -> Result<()> {
    if !args.input.exists() {
        anyhow::bail!("Input file does not exist: {}", args.input.display());
    }

    let level: PdfALevel = args.level.into();
    let converter = build_converter(&args);

    info!("Converting {} -> {} ({level})", args.input.display(), args.output.display());

    let result = converter.convert(&args.input, &args.output)?;
    if !result.success {
        let message = if result.errors.is_empty() {
            "Conversion failed".to_string()
        } else {
            result.errors.join("; ")
        };
        anyhow::bail!(message);
    }

    println!("Converted: {} -> {}", args.input.display(), args.output.display());
    for warning in &result.warnings {
        eprintln!("Warning: {warning}");
    }
    Ok(())
}

/// Print metadata and basic information for a PDF file.
pub fn run_info(args: InfoArgs) -> Result<()> {
    if !args.input.exists() {
        anyhow::bail!("Input file does not exist: {}", args.input.display());
    }

    let metadata = std::fs::metadata(&args.input)
        .with_context(|| format!("Failed to read {}", args.input.display()))?;
    let converter = GhostscriptConverter::new(ConversionOptions::default());
    let info = converter.info(&args.input)?;

    println!("File:          {}", args.input.display());
    println!("Size:          {} bytes", metadata.len());

    if let Ok(modified) = metadata.modified() {
        if let Ok(duration) = modified.elapsed() {
            println!("Age:           {}s ago", duration.as_secs());
        }
    }

    match info.pages {
        Some(pages) => println!("Pages:         {pages}"),
        None => println!("Pages:         (unknown)"),
    }
    print_optional("Title", info.title.as_deref());
    print_optional("Author", info.author.as_deref());
    print_optional("Subject", info.subject.as_deref());
    print_optional("Creator", info.creator.as_deref());
    print_optional("Producer", info.producer.as_deref());
    print_optional("Creation date", info.creation_date.as_deref());

    let encrypted = match info.is_encrypted {
        Some(true) => "yes",
        Some(false) => "no",
        None => "unknown",
    };
    println!("Encrypted:     {encrypted}");

    match info.pdf_a_level {
        Some(level) => println!("PDF/A level:   {level}"),
        None => println!("PDF/A level:   (not detected)"),
    }

    let is_pdf = std::fs::read(&args.input)
        .ok()
        .and_then(|bytes| bytes.get(0..5).map(|header| header == b"%PDF-"))
        .unwrap_or(false);
    println!("Format:        {}", if is_pdf { "PDF" } else { "Unknown" });

    Ok(())
}

fn print_optional(label: &str, value: Option<&str>) {
    if let Some(value) = value {
        println!("{:<14} {}", format!("{label}:"), value);
    }
}

use std::path::PathBuf;

use anyhow::{Context, Result};
use log::info;
use pdfa_core::types::PdfALevel;
use pdfa_core::{ConversionOptions, Converter};
use pdfa_ghostscript::GhostscriptConverter;

#[allow(clippy::too_many_arguments)]
pub fn build_converter(
    level: PdfALevel,
    validate: bool,
    embed_fonts: Option<bool>,
    compress: Option<bool>,
    color_profile: Option<String>,
    title: Option<String>,
    author: Option<String>,
    subject: Option<String>,
    creator: Option<String>,
    ghostscript_path: Option<PathBuf>,
) -> GhostscriptConverter {
    let mut builder = ConversionOptions::builder().level(level).validate(validate);

    if let Some(v) = embed_fonts {
        builder = builder.embed_fonts(v);
    }
    if let Some(v) = compress {
        builder = builder.compress(v);
    }
    if let Some(v) = color_profile {
        builder = builder.color_profile(v);
    }
    if let Some(v) = title {
        builder = builder.title(v);
    }
    if let Some(v) = author {
        builder = builder.author(v);
    }
    if let Some(v) = subject {
        builder = builder.subject(v);
    }
    if let Some(v) = creator {
        builder = builder.creator(v);
    }

    let options = builder.build();

    match ghostscript_path {
        Some(p) => GhostscriptConverter::new(options).with_ghostscript_path(p),
        None => GhostscriptConverter::new(options),
    }
}

#[allow(clippy::too_many_arguments)]
pub fn run_convert(
    input: PathBuf,
    output: PathBuf,
    level: PdfALevel,
    validate: bool,
    embed_fonts: Option<bool>,
    compress: Option<bool>,
    color_profile: Option<String>,
    title: Option<String>,
    author: Option<String>,
    subject: Option<String>,
    creator: Option<String>,
    ghostscript_path: Option<PathBuf>,
) -> Result<()> {
    if !input.exists() {
        anyhow::bail!("Input file does not exist: {}", input.display());
    }

    let converter = build_converter(
        level,
        validate,
        embed_fonts,
        compress,
        color_profile,
        title,
        author,
        subject,
        creator,
        ghostscript_path,
    );

    info!("Converting {} → {} (PDF/A {:?})", input.display(), output.display(), level);

    let result = converter.convert(&input, &output)?;

    if result.success {
        println!("✓ Converted: {} → {}", input.display(), output.display());
        for w in &result.warnings {
            log::warn!("{}", w);
        }
    } else {
        for e in &result.errors {
            eprintln!("Error: {}", e);
        }
        anyhow::bail!("Conversion failed");
    }

    if validate {
        info!("Validating {} against PDF/A {:?} ...", output.display(), level);
        let val_result = converter.validate(&output)?;
        if val_result.valid {
            println!("✓ Validation passed: {} is PDF/A {:?} compliant", output.display(), level);
        } else {
            println!(
                "✗ Validation failed: {} is not PDF/A {:?} compliant",
                output.display(),
                level
            );
            for e in &val_result.errors {
                eprintln!("  Validation error: {}", e);
            }
        }
    }

    Ok(())
}

pub fn run_validate(
    input: PathBuf,
    level: PdfALevel,
    ghostscript_path: Option<PathBuf>,
) -> Result<()> {
    if !input.exists() {
        anyhow::bail!("Input file does not exist: {}", input.display());
    }

    let options = ConversionOptions::builder().level(level).validate(true).build();

    let converter = match ghostscript_path {
        Some(p) => GhostscriptConverter::new(options).with_ghostscript_path(p),
        None => GhostscriptConverter::new(options),
    };

    info!("Validating {} against PDF/A {:?} ...", input.display(), level);

    let result = converter.validate(&input)?;

    if result.valid {
        println!("✓ {} is PDF/A {:?} compliant", input.display(), level);
    } else {
        println!("✗ {} is NOT PDF/A {:?} compliant", input.display(), level);
        for e in &result.errors {
            eprintln!("  Error: {}", e);
        }
        anyhow::bail!("Validation failed");
    }

    Ok(())
}

pub fn run_info(input: PathBuf, ghostscript_path: Option<PathBuf>) -> Result<()> {
    if !input.exists() {
        anyhow::bail!("Input file does not exist: {}", input.display());
    }

    let options = ConversionOptions::default();
    let converter = match ghostscript_path {
        Some(p) => GhostscriptConverter::new(options).with_ghostscript_path(p),
        None => GhostscriptConverter::new(options),
    };

    let metadata =
        std::fs::metadata(&input).with_context(|| format!("Failed to read {}", input.display()))?;

    let info = converter.info(&input)?;

    println!("File:   {}", input.display());
    println!("Size:   {} bytes", metadata.len());

    if let Ok(modified) = metadata.modified() {
        if let Ok(duration) = modified.elapsed() {
            println!("Age:    {}s ago", duration.as_secs());
        }
    }

    if let Some(pages) = info.pages {
        println!("Pages:  {}", pages);
    } else {
        println!("Pages:  (unknown)");
    }

    if let Some(title) = info.title {
        println!("Title:  {}", title);
    }
    if let Some(author) = info.author {
        println!("Author: {}", author);
    }

    // Detect if file starts with PDF magic bytes
    let is_pdf = std::fs::read(&input)
        .ok()
        .and_then(|bytes| bytes.get(0..5).map(|h| h == b"%PDF-"))
        .unwrap_or(false);

    println!("Format: {}", if is_pdf { "PDF" } else { "Unknown" });

    Ok(())
}

//! Build Ghostscript command-line arguments for PDF/A conversion.

use std::path::Path;

use pdfa_core::options::ConversionOptions;
use pdfa_core::types::PdfALevel;

/// The PDF/A level discriminator value passed to `-dPDFA=`.
pub fn pdfa_code(level: PdfALevel) -> &'static str {
    match level {
        PdfALevel::PdfA1b | PdfALevel::PdfA1a => "1",
        PdfALevel::PdfA2b | PdfALevel::PdfA2a | PdfALevel::PdfA2u => "2",
        PdfALevel::PdfA3b | PdfALevel::PdfA3a | PdfALevel::PdfA3u => "3",
    }
}

/// Build the arguments for a PDF/A conversion.
///
/// A PDF/A prefix file containing the output intent and an explicit ICC
/// profile are required for compliant output.
pub fn build_convert_args(
    input: &Path,
    output: &Path,
    options: &ConversionOptions,
    icc_profile: &Path,
    prefix_path: &Path,
) -> Vec<String> {
    let mut args = vec![
        "-dNOPAUSE".into(),
        "-dBATCH".into(),
        "-dSAFER".into(),
        format!("--permit-file-read={}", icc_profile.display()),
        "-sDEVICE=pdfwrite".into(),
        format!("-sOutputFile={}", output.display()),
        format!("-dPDFA={}", pdfa_code(options.level)),
        "-sColorConversionStrategy=RGB".into(),
        "-dPDFACompatibilityPolicy=1".into(),
    ];

    if options.embed_fonts {
        args.push("-dEmbedAllFonts=true".into());
    }

    if options.compress {
        args.push("-dCompressPages=true".into());
        args.push("-dAutoFilterColorImages=true".into());
        args.push("-dAutoFilterGrayImages=true".into());
        args.push("-dAutoFilterMonoImages=true".into());
        args.push("-dDownsampleColorImages=true".into());
        args.push("-dDownsampleGrayImages=true".into());
        args.push("-dDownsampleMonoImages=true".into());
        args.push("-dColorImageDownsampleType=/Bicubic".into());
        args.push("-dGrayImageDownsampleType=/Bicubic".into());
        args.push("-dMonoImageDownsampleType=/Subsample".into());
        args.push("-dColorImageResolution=150".into());
        args.push("-dGrayImageResolution=150".into());
        args.push("-dMonoImageResolution=300".into());
    }

    args.push(prefix_path.display().to_string());
    args.push(input.display().to_string());

    if let Some(docinfo) = build_docinfo_pdfmark(options) {
        args.push("-c".into());
        args.push(docinfo);
    }

    args
}

/// Build the PostScript prefix that declares the PDF/A output intent.
pub fn build_pdfa_prefix(icc_profile: &Path, components: u8) -> String {
    let icc_path = escape_ps_string(&icc_profile.display().to_string());
    format!(
        "%!\n\
         /ICCProfile ({icc_path}) def\n\
         [/_objdef {{icc_PDFA}} /type /stream /OBJ pdfmark\n\
         [{{icc_PDFA}} << /N {components} >> /PUT pdfmark\n\
         [{{icc_PDFA}} ICCProfile (r) file /PUT pdfmark\n\
         [/_objdef {{OutputIntent_PDFA}} /type /dict /OBJ pdfmark\n\
         [{{OutputIntent_PDFA}} << /Type /OutputIntent /S /GTS_PDFA1 \
         /DestOutputProfile {{icc_PDFA}} /OutputConditionIdentifier (sRGB) >> /PUT pdfmark\n\
         [{{Catalog}} << /OutputIntents [ {{OutputIntent_PDFA}} ] >> /PUT pdfmark\n"
    )
}

/// Build an optional PDFMARK command that writes document metadata.
pub fn build_docinfo_pdfmark(options: &ConversionOptions) -> Option<String> {
    let mut entries = Vec::new();

    if let Some(title) = &options.title {
        entries.push(format!("/Title {}", pdfmark_string(title)));
    }
    if let Some(author) = &options.author {
        entries.push(format!("/Author {}", pdfmark_string(author)));
    }
    if let Some(subject) = &options.subject {
        entries.push(format!("/Subject {}", pdfmark_string(subject)));
    }
    if let Some(creator) = &options.creator {
        entries.push(format!("/Creator {}", pdfmark_string(creator)));
    }

    if entries.is_empty() {
        None
    } else {
        Some(format!("[ {} /DOCINFO pdfmark", entries.join(" ")))
    }
}

fn escape_ps_string(value: &str) -> String {
    let mut escaped = String::with_capacity(value.len());
    for ch in value.chars() {
        match ch {
            '\\' => escaped.push_str("\\\\"),
            '(' => escaped.push_str("\\("),
            ')' => escaped.push_str("\\)"),
            '\r' | '\n' => escaped.push(' '),
            _ => escaped.push(ch),
        }
    }
    escaped
}

fn pdfmark_string(value: &str) -> String {
    if value.is_ascii() {
        format!("({})", escape_ps_string(value))
    } else {
        let mut hex = String::from("<FEFF");
        for unit in value.encode_utf16() {
            hex.push_str(&format!("{unit:04X}"));
        }
        hex.push('>');
        hex
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::path::Path;

    #[test]
    fn test_pdfa_code_values() {
        assert_eq!(pdfa_code(PdfALevel::PdfA1b), "1");
        assert_eq!(pdfa_code(PdfALevel::PdfA2b), "2");
        assert_eq!(pdfa_code(PdfALevel::PdfA2u), "2");
        assert_eq!(pdfa_code(PdfALevel::PdfA3b), "3");
    }

    #[test]
    fn test_build_convert_args_basic() {
        let options = ConversionOptions::default();
        let args = build_convert_args(
            Path::new("/tmp/in.pdf"),
            Path::new("/tmp/out.pdf"),
            &options,
            Path::new("/tmp/srgb.icc"),
            Path::new("/tmp/prefix.ps"),
        );

        assert!(args.contains(&"-dNOPAUSE".into()));
        assert!(args.contains(&"-dBATCH".into()));
        assert!(args.contains(&"-dSAFER".into()));
        assert!(args.contains(&"-sDEVICE=pdfwrite".into()));
        assert!(args.contains(&"-dPDFA=2".into()));
        assert!(args.contains(&"-sColorConversionStrategy=RGB".into()));
        assert!(args.contains(&"-dEmbedAllFonts=true".into()));
        assert!(args.contains(&"-dPDFACompatibilityPolicy=1".into()));
        assert!(args.contains(&"--permit-file-read=/tmp/srgb.icc".into()));
        assert!(args.iter().any(|a| a.starts_with("-sOutputFile=")));
        assert!(args.contains(&"/tmp/prefix.ps".into()));
        assert!(args.contains(&"/tmp/in.pdf".into()));
        assert!(!args.contains(&"-dPDFMARKWORKS=true".into()));
    }

    #[test]
    fn test_build_convert_args_with_metadata() {
        let options = ConversionOptions::builder()
            .title("Test (Document)")
            .author("Alice")
            .subject("Testing")
            .creator("JUnit")
            .build();
        let args = build_convert_args(
            Path::new("in.pdf"),
            Path::new("out.pdf"),
            &options,
            Path::new("srgb.icc"),
            Path::new("prefix.ps"),
        );

        let c_index = args.iter().position(|a| a == "-c").expect("-c metadata script");
        let script = &args[c_index + 1];
        assert!(script.contains("/Title (Test \\(Document\\))"));
        assert!(script.contains("/Author (Alice)"));
        assert!(script.contains("/DOCINFO pdfmark"));
    }

    #[test]
    fn test_build_pdfa_prefix() {
        let prefix = build_pdfa_prefix(Path::new("/tmp/srgb.icc"), 3);
        assert!(prefix.contains("/ICCProfile (/tmp/srgb.icc)"));
        assert!(prefix.contains("<< /N 3 >>"));
        assert!(prefix.contains("/GTS_PDFA1"));
        assert!(prefix.contains("/OutputIntents"));
    }

    #[test]
    fn test_build_docinfo_pdfmark_none_when_empty() {
        assert!(build_docinfo_pdfmark(&ConversionOptions::default()).is_none());
    }

    #[test]
    fn test_docinfo_unicode_uses_utf16_hex() {
        let options = ConversionOptions::builder().title("Résumé").build();
        let script = build_docinfo_pdfmark(&options).unwrap();
        assert!(script.contains("<FEFF"));
        assert!(script.contains("/Title"));
    }

    #[test]
    fn test_convert_args_not_compress() {
        let options = ConversionOptions::builder().compress(false).build();
        let args = build_convert_args(
            Path::new("in.pdf"),
            Path::new("out.pdf"),
            &options,
            Path::new("srgb.icc"),
            Path::new("prefix.ps"),
        );

        assert!(!args.contains(&"-dDownsampleColorImages=true".into()));
    }
}

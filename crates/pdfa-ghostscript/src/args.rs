/// Build Ghostscript command-line arguments for PDF/A conversion.

use std::path::Path;

use pdfa_core::types::PdfALevel;

use crate::platform::null_device;

/// The PDF/A level discriminator value passed to `-dPDFA=`.
pub fn pdfa_code(level: PdfALevel) -> &'static str {
    match level {
        PdfALevel::PdfA1b | PdfALevel::PdfA1a => "1",
        PdfALevel::PdfA2b | PdfALevel::PdfA2a | PdfALevel::PdfA2u => "2",
        PdfALevel::PdfA3b | PdfALevel::PdfA3a | PdfALevel::PdfA3u => "3",
    }
}

/// Whether the level requires tagged PDF (PDF/A-1a, 2a, 3a).
pub fn requires_tagged(level: PdfALevel) -> bool {
    matches!(level, PdfALevel::PdfA1a | PdfALevel::PdfA2a | PdfALevel::PdfA3a)
}

/// Whether the level requires Unicode mapping (PDF/A-2u, 3u).
pub fn requires_unicode(level: PdfALevel) -> bool {
    matches!(level, PdfALevel::PdfA2u | PdfALevel::PdfA3u)
}

/// Build the core Ghostscript arguments for PDF/A conversion.
pub fn build_convert_args(
    input: &Path,
    output: &Path,
    level: PdfALevel,
    embed_fonts: bool,
    compress: bool,
    color_profile: Option<&str>,
) -> Vec<String> {
    let mut args = vec![
        "-dNOPAUSE".into(),
        "-dBATCH".into(),
        "-dSAFER".into(),
        "-sDEVICE=pdfwrite".into(),
        format!("-sOutputFile={}", output.display()),
        format!("-dPDFA={}", pdfa_code(level)),
    ];

    if embed_fonts {
        args.push("-dEmbedAllFonts=true".into());
    }

    if compress {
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

    if let Some(profile) = color_profile {
        args.push("-sColorConversionStrategy=/UseDeviceIndependentColor".into());
        args.push(format!("-sDefaultRGBProfile={}", profile));
        args.push(format!("-sDefaultCMYKProfile={}", profile));
    }

    if requires_tagged(level) {
        args.push("-dPDFMARKWORKS=true".into());
    }

    if requires_unicode(level) {
        args.push("-dProcessColorModel=/DeviceRGB".into());
    }

    args.push("-dPDFACompatibilityPolicy=1".into());

    args.push(input.display().to_string());

    args
}

/// Build arguments for validating a PDF against a PDF/A level.
pub fn build_validate_args(input: &Path, level: PdfALevel) -> Vec<String> {
    vec![
        "-dNOPAUSE".into(),
        "-dBATCH".into(),
        "-dSAFER".into(),
        "-sDEVICE=pdfwrite".into(),
        format!("-dPDFA={}", pdfa_code(level)),
        "-dPDFACompatibilityPolicy=1".into(),
        format!("-sOutputFile={}", null_device()),
        input.display().to_string(),
    ]
}

/// Build arguments for extracting basic PDF info (page count).
pub fn build_info_args(input: &Path) -> Vec<String> {
    vec![
        "-dNOPAUSE".into(),
        "-dBATCH".into(),
        "-dSAFER".into(),
        "-dNODISPLAY".into(),
        "-c".into(),
        format!(
            "({}) (r) file runpdfbegin pdfpagecount = quit",
            input.display().to_string().replace('\\', "/").replace('(', "\\(").replace(')', "\\)")
        ),
    ]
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
    fn test_requires_tagged() {
        assert!(requires_tagged(PdfALevel::PdfA1a));
        assert!(requires_tagged(PdfALevel::PdfA2a));
        assert!(requires_tagged(PdfALevel::PdfA3a));
        assert!(!requires_tagged(PdfALevel::PdfA1b));
        assert!(!requires_tagged(PdfALevel::PdfA2b));
        assert!(!requires_tagged(PdfALevel::PdfA2u));
    }

    #[test]
    fn test_requires_unicode() {
        assert!(requires_unicode(PdfALevel::PdfA2u));
        assert!(requires_unicode(PdfALevel::PdfA3u));
        assert!(!requires_unicode(PdfALevel::PdfA1b));
        assert!(!requires_unicode(PdfALevel::PdfA2b));
        assert!(!requires_unicode(PdfALevel::PdfA2a));
    }

    #[test]
    fn test_build_convert_args_basic() {
        let args = build_convert_args(
            Path::new("/tmp/in.pdf"),
            Path::new("/tmp/out.pdf"),
            PdfALevel::PdfA2b,
            true,
            true,
            None,
        );

        assert!(args.contains(&"-dNOPAUSE".into()));
        assert!(args.contains(&"-dBATCH".into()));
        assert!(args.contains(&"-dSAFER".into()));
        assert!(args.contains(&"-sDEVICE=pdfwrite".into()));
        assert!(args.contains(&"-dPDFA=2".into()));
        assert!(args.contains(&"-dEmbedAllFonts=true".into()));
        assert!(args.contains(&"-dPDFACompatibilityPolicy=1".into()));
        assert!(args.iter().any(|a| a.starts_with("-sOutputFile=")));
        assert!(args.contains(&"/tmp/in.pdf".into()));
    }

    #[test]
    fn test_build_convert_args_tagged() {
        let args = build_convert_args(
            Path::new("in.pdf"),
            Path::new("out.pdf"),
            PdfALevel::PdfA1a,
            true,
            false,
            None,
        );

        assert!(args.contains(&"-dPDFMARKWORKS=true".into()));
    }

    #[test]
    fn test_build_convert_args_color_profile() {
        let args = build_convert_args(
            Path::new("in.pdf"),
            Path::new("out.pdf"),
            PdfALevel::PdfA2b,
            true,
            false,
            Some("sRGB.icc"),
        );

        assert!(args.iter().any(|a| a.contains("sRGB.icc")));
        assert!(args.contains(&"-sColorConversionStrategy=/UseDeviceIndependentColor".into()));
    }

    #[test]
    fn test_build_validate_args() {
        let args = build_validate_args(Path::new("/tmp/in.pdf"), PdfALevel::PdfA2b);

        assert!(args.contains(&"-dPDFA=2".into()));
        assert!(args.iter().any(|a| a.starts_with("-sOutputFile=")));
        assert!(args.contains(&"/tmp/in.pdf".into()));
    }

    #[test]
    fn test_build_info_args() {
        let args = build_info_args(Path::new("/tmp/doc.pdf"));

        assert!(args.contains(&"-dNODISPLAY".into()));
        assert!(args.contains(&"-c".into()));
        assert!(args.iter().any(|a| a.contains("runpdfbegin")));
        assert!(args.iter().any(|a| a.contains("pdfpagecount")));
    }

    #[test]
    fn test_convert_args_not_compress() {
        let args = build_convert_args(
            Path::new("in.pdf"),
            Path::new("out.pdf"),
            PdfALevel::PdfA2b,
            true,
            false,
            None,
        );

        assert!(!args.contains(&"-dDownsampleColorImages=true".into()));
    }
}
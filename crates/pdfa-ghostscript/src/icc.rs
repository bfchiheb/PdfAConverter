//! ICC profile discovery and inspection for PDF/A output intents.

use std::path::{Path, PathBuf};
use std::process::Command;

use pdfa_core::error::{PdfAError, Result};

/// Return the number of color components in an ICC profile (1, 3, or 4).
///
/// Falls back to 3 (RGB) if the profile cannot be read or has an unknown
/// color space signature.
pub fn icc_components(profile: &Path) -> u8 {
    let Ok(bytes) = std::fs::read(profile) else {
        return 3;
    };
    if bytes.len() < 20 {
        return 3;
    }
    match &bytes[16..20] {
        b"GRAY" => 1,
        b"RGB " => 3,
        b"CMYK" => 4,
        _ => 3,
    }
}

/// Resolve the ICC profile used for the PDF/A output intent.
///
/// If `configured` is set, it must point to an existing file. Otherwise,
/// common sRGB ICC profile locations and Ghostscript resource directories
/// are searched.
pub fn resolve_icc_profile(gs_path: &Path, configured: Option<&str>) -> Result<PathBuf> {
    if let Some(path) = configured {
        let path = PathBuf::from(path);
        if path.is_file() {
            return Ok(path);
        }
        return Err(PdfAError::Configuration(format!(
            "ICC color profile not found: {}",
            path.display()
        )));
    }

    find_srgb_profile(gs_path).ok_or_else(|| {
        PdfAError::Configuration(
            "No sRGB ICC profile found for PDF/A output intent. \
             Install Ghostscript's ICC profiles or set color_profile explicitly."
                .into(),
        )
    })
}

fn find_srgb_profile(gs_path: &Path) -> Option<PathBuf> {
    candidate_profiles(gs_path).into_iter().find(|candidate| candidate.is_file())
}

fn candidate_profiles(gs_path: &Path) -> Vec<PathBuf> {
    let mut candidates = Vec::new();

    if let Some(dir) = gs_path.parent() {
        candidates.push(dir.join("iccprofiles").join("srgb.icc"));
        candidates.push(dir.join("..").join("iccprofiles").join("srgb.icc"));
        candidates.push(
            dir.join("..").join("share").join("ghostscript").join("iccprofiles").join("srgb.icc"),
        );
    }

    // Parse Ghostscript's search path to locate its resource installation.
    if let Ok(output) = Command::new(gs_path).arg("-h").output() {
        let stdout = String::from_utf8_lossy(&output.stdout);
        for line in stdout.lines() {
            for part in line.split(':') {
                let dir = part.trim();
                if !dir.starts_with('/') {
                    continue;
                }
                let dir = Path::new(dir);
                if !dir.is_dir() {
                    continue;
                }
                candidates.push(dir.join("srgb.icc"));
                candidates.push(dir.join("iccprofiles").join("srgb.icc"));
                if let Some(parent) = dir.parent() {
                    candidates.push(parent.join("iccprofiles").join("srgb.icc"));
                }
            }
        }
    }

    for path in [
        "/usr/share/color/icc/ghostscript/srgb.icc",
        "/usr/local/share/color/icc/ghostscript/srgb.icc",
        "/opt/homebrew/share/color/icc/ghostscript/srgb.icc",
        "/usr/share/ghostscript/iccprofiles/srgb.icc",
        "/usr/local/share/ghostscript/iccprofiles/srgb.icc",
        "/usr/share/color/icc/ghostscript/default_rgb.icc",
    ] {
        candidates.push(PathBuf::from(path));
    }

    candidates
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_icc_components_missing_file_defaults_to_rgb() {
        assert_eq!(icc_components(Path::new("/nonexistent/profile.icc")), 3);
    }

    #[test]
    fn test_configured_profile_must_exist() {
        let result = resolve_icc_profile(Path::new("gs"), Some("/nonexistent/profile.icc"));
        assert!(matches!(result, Err(PdfAError::Configuration(_))));
    }
}

//! Parse Ghostscript stderr output into structured errors and warnings.

/// Lines containing these substrings are treated as informational noise and filtered out.
const NOISE_MARKERS: &[&str] = &[
    "GPL Ghostscript",
    "Copyright",
    "This software is supplied",
    "Loading Nimbus",
    "Loading Standard",
    "Can't find (or open)",
    "sfopen:",
    ">>showpage, press",
    "Operand stack:",
];

/// Lines containing these substrings are treated as warnings.
const WARNING_MARKERS: &[&str] = &["Warning", "warn", "WARNING"];

/// Parse Ghostscript stderr output into separate error and warning strings.
pub fn parse_stderr(stderr: &str) -> (Vec<String>, Vec<String>) {
    let mut errors = Vec::new();
    let mut warnings = Vec::new();

    for line in stderr.lines() {
        let trimmed = line.trim();
        if trimmed.is_empty() {
            continue;
        }

        if is_noise(trimmed) {
            continue;
        }

        if is_error(trimmed) {
            errors.push(trimmed.to_string());
        } else if is_warning(trimmed) {
            warnings.push(trimmed.to_string());
        } else {
            errors.push(trimmed.to_string());
        }
    }

    (errors, warnings)
}

fn is_noise(line: &str) -> bool {
    NOISE_MARKERS.iter().any(|m| line.contains(m))
}

fn is_error(line: &str) -> bool {
    line.contains("Error")
        || line.contains("error")
        || line.contains("ERROR")
        || line.contains("Failed")
        || line.contains("failed")
        || line.contains("Unrecoverable")
        || line.contains("undefined")
        || line.contains("Invalid")
        || line.contains("invalid")
        || line.contains("typecheck")
        || line.contains("rangecheck")
        || line.contains("stackoverflow")
        || line.contains("ioerror")
        || line.contains("cannot")
        || line.contains("Cannot")
        || line.contains("Permission")
        || line.contains("Syntax Error")
        || line.contains("PDF/A")
        || line.contains("This file is not")
}

fn is_warning(line: &str) -> bool {
    WARNING_MARKERS.iter().any(|m| line.contains(m))
        || line.contains("Substituting font")
        || line.contains("similar glyphs")
        || line.contains("missing")
        || line.contains("No glyph")
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_parse_empty_stderr() {
        let (errors, warnings) = parse_stderr("");
        assert!(errors.is_empty());
        assert!(warnings.is_empty());
    }

    #[test]
    fn test_parse_noise_lines_are_filtered() {
        let stderr = "\
GPL Ghostscript 10.02.0 (2024-05-02)
Copyright (C) 2024 Artifex Software, Inc.
Loading NimbusMon-Regular font from /usr/share/fonts...
";
        let (errors, warnings) = parse_stderr(stderr);
        assert!(errors.is_empty() || warnings.is_empty());
    }

    #[test]
    fn test_parse_actual_error() {
        let stderr =
            "GPL Ghostscript 10.02.0 (2024-05-02)\nError: /undefined in --run--\nOperand stack:\n";
        let (errors, _warnings) = parse_stderr(stderr);
        assert_eq!(errors.len(), 1);
        assert!(errors[0].contains("/undefined"));
    }

    #[test]
    fn test_parse_warning() {
        let stderr =
            "GPL Ghostscript 10.02.0 (2024-05-02)\nSubstituting font Courier for CourierNew\n";
        let (_errors, warnings) = parse_stderr(stderr);
        assert_eq!(warnings.len(), 1);
        assert!(warnings[0].contains("Substituting font"));
    }

    #[test]
    fn test_parse_pdfa_error() {
        let stderr =
            "GPL Ghostscript 10.02.0 (2024-05-02)\nPDF/A: This file is not PDF/A-2b compliant\n";
        let (errors, _warnings) = parse_stderr(stderr);
        assert_eq!(errors.len(), 1);
        assert!(errors[0].contains("PDF/A"));
    }

    #[test]
    fn test_parse_multiple_lines() {
        let stderr = "\
Error: /typecheck in --run--
Operand stack:
WARNING: Missing glyph for char 0x20
GPL Ghostscript 10.02.0
Failed to open file
";
        let (errors, warnings) = parse_stderr(stderr);
        assert!(errors.len() >= 2);
        assert_eq!(warnings.len(), 1);
    }
}

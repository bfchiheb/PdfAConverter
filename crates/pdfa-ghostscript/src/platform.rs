/// Platform-specific helpers for the Ghostscript backend.

use std::path::PathBuf;

/// Return the path to the null device for the current platform.
pub fn null_device() -> &'static str {
    if cfg!(target_os = "windows") { "NUL" } else { "/dev/null" }
}

/// Return possible Ghostscript executable names, ordered by preference.
pub fn gs_executable_names() -> &'static [&'static str] {
    if cfg!(target_os = "windows") {
        &["gswin64c.exe", "gswin32c.exe", "gs.exe"]
    } else {
        &["gs"]
    }
}

// ── discovery methods ────────────────────────────────────────────────

/// Try `which` / `where` to locate Ghostscript on `PATH`.
fn try_which() -> Option<PathBuf> {
    let names = gs_executable_names();
    let which_cmd = if cfg!(target_os = "windows") { "where" } else { "which" };

    for name in names {
        let output = std::process::Command::new(which_cmd)
            .arg(name)
            .output()
            .ok()?;

        if output.status.success() {
            let stdout = String::from_utf8_lossy(&output.stdout);
            for line in stdout.lines() {
                let trimmed = line.trim();
                if !trimmed.is_empty() {
                    let path = std::path::Path::new(trimmed);
                    if path.exists() {
                        return Some(path.to_path_buf());
                    }
                }
            }
        }
    }
    None
}

/// Try `command -v gs` as a POSIX fallback when `which` is not available.
fn try_command_v() -> Option<PathBuf> {
    if cfg!(target_os = "windows") {
        return None;
    }

    let output = std::process::Command::new("sh")
        .args(["-c", "command -v gs"])
        .output()
        .ok()?;

    if output.status.success() {
        let stdout = String::from_utf8_lossy(&output.stdout);
        let trimmed = stdout.trim();
        if !trimmed.is_empty() {
            let path = std::path::Path::new(trimmed);
            if path.exists() {
                return Some(path.to_path_buf());
            }
        }
    }
    None
}

/// Try spawning `gs --version` directly via the shell to test if it is on
/// `PATH`.
fn try_direct_spawn() -> Option<PathBuf> {
    let output = std::process::Command::new("gs")
        .arg("--version")
        .output()
        .ok()?;

    if output.status.success() {
        // We know "gs" resolves; return just "gs" and let the caller
        // use it bare (the kernel will PATH-resolve it again).
        Some(PathBuf::from("gs"))
    } else {
        None
    }
}

/// Return common Ghostscript installation paths for the current platform.
pub fn common_gs_paths() -> Vec<PathBuf> {
    let mut paths = Vec::new();

    if cfg!(target_os = "windows") {
        let pf = env_var("ProgramFiles", r"C:\Program Files");
        let pf86 = env_var("ProgramFiles(x86)", r"C:\Program Files (x86)");

        for ver in &["10.06.0", "10.05.0", "10.04.0", "10.03.0", "10.02.0",
                     "10.01.2", "10.01.1", "10.01.0", "10.00.0", "9.56.1",
                     "9.55.0", "9.54.0", "9.53.3", "9.52", "9.50", "9.27"] {
            paths.push(PathBuf::from(&pf).join("gs").join(ver).join("bin").join("gswin64c.exe"));
            paths.push(PathBuf::from(&pf86).join("gs").join(ver).join("bin").join("gswin32c.exe"));
        }
    } else {
        for p in &["/usr/bin/gs", "/usr/local/bin/gs", "/opt/homebrew/bin/gs",
                   "/snap/bin/gs", "/opt/local/bin/gs", "/usr/pkg/bin/gs",
                   "/usr/local/opt/ghostscript/bin/gs"] {
            paths.push(PathBuf::from(p));
        }
    }

    paths
}

fn env_var(key: &str, default: &str) -> String {
    std::env::var(key).unwrap_or_else(|_| default.to_string())
}

/// Search for Ghostscript on the system.
///
/// Tries, in order:
/// 1. `which` / `where` on `PATH`
/// 2. `command -v gs` (POSIX fallback)
/// 3. Direct `gs --version` spawn
/// 4. Well-known installation paths
pub fn find_ghostscript() -> Option<PathBuf> {
    try_which()
        .or_else(try_command_v)
        .or_else(try_direct_spawn)
        .or_else(|| {
            for path in common_gs_paths() {
                if path.exists() {
                    return Some(path);
                }
            }
            None
        })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_null_device_content() {
        let dev = null_device();
        assert!(!dev.is_empty());
        if cfg!(target_os = "windows") {
            assert_eq!(dev, "NUL");
        } else {
            assert_eq!(dev, "/dev/null");
        }
    }

    #[test]
    fn test_gs_names_non_empty() {
        assert!(!gs_executable_names().is_empty());
    }

    #[test]
    fn test_common_paths_contain_gs() {
        for p in &common_gs_paths() {
            let s = p.to_string_lossy();
            assert!(s.contains("gs") || s.contains("GS"), "path {s} should reference gs");
        }
    }

    #[test]
    fn test_try_direct_spawn() {
        // This test will pass regardless of whether GS is installed
        // (the function returns None if spawning fails).
        let result = try_direct_spawn();
        if let Some(ref path) = result {
            assert_eq!(path.as_os_str(), "gs");
        }
    }

    #[test]
    fn test_find_ghostscript_returns_path_or_none() {
        let result = find_ghostscript();
        // Either result is Some (exists) or None (not found); both valid.
        if let Some(ref path) = result {
            assert!(path.exists() || path.as_os_str() == "gs",
                    "found path {path:?} should exist");
        }
    }
}
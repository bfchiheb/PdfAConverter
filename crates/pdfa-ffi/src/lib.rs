//! C-compatible FFI for the PDF/A converter.
//!
//! # Memory model
//!
//! - `PdfAConverter` is opaque; create it with `pdfa_converter_new` and release
//!   it with `pdfa_converter_free`.
//! - Options and result structs are caller-owned and must be zero-initialized
//!   before use. Result structs are fully overwritten by the operation functions.
//! - String fields in result structs are allocated by this library and must be
//!   released with the matching `pdfa_converter_free_*` function.
//! - `pdfa_free_string` releases strings returned directly by this library.
//! - Null pointers are handled without dereferencing unless documented otherwise.
//! - Warnings strings are newline-separated.

// C ABI functions receive raw pointers from foreign callers by contract.
#![allow(clippy::not_unsafe_ptr_arg_deref)]

use std::ffi::{CStr, CString};
use std::os::raw::c_char;
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::path::PathBuf;
use std::ptr;

use pdfa_core::{
    options::ConversionOptions,
    types::{ConversionResult, PdfALevel, PdfInfo, ValidationResult},
    Converter,
};
use pdfa_ghostscript::GhostscriptConverter;

// ── C-compatible types ───────────────────────────────────────────────

/// Options passed to `pdfa_converter_new`.
///
/// `level` must be one of the `PDFA_LEVEL_*` values defined in the C header.
#[repr(C)]
pub struct PdfAConversionOptions {
    pub level: i32,
    pub validate: bool,
    pub embed_fonts: bool,
    pub compress: bool,
    pub color_profile: *const c_char,
    pub title: *const c_char,
    pub author: *const c_char,
    pub subject: *const c_char,
    pub creator: *const c_char,
    pub ghostscript_path: *const c_char,
}

/// Result of a conversion operation.
///
/// The caller must call `pdfa_converter_free_result` to release all allocated
/// string fields.
#[repr(C)]
pub struct PdfAConversionResult {
    pub success: bool,
    pub error_message: *mut c_char,
    pub output_path: *mut c_char,
    /// Warnings reported during conversion, separated by `\n`.
    pub warnings: *mut c_char,
}

/// Result of a validation operation.
///
/// The caller must call `pdfa_converter_free_validation_result` to release all
/// allocated string fields.
#[repr(C)]
pub struct PdfAValidationResult {
    pub valid: bool,
    /// PDF/A level code, or `-1` if none was reported.
    pub pdf_a_level: i32,
    pub error_message: *mut c_char,
    /// Warnings reported during validation, separated by `\n`.
    pub warnings: *mut c_char,
}

/// Metadata about a PDF file.
///
/// The caller must call `pdfa_converter_free_info_result` to release all
/// allocated string fields.
#[repr(C)]
pub struct PdfAInfoResult {
    pub pages: i32,
    /// `-1` if unknown, `0` if not encrypted, `1` if encrypted.
    pub is_encrypted: i32,
    /// PDF/A level code, or `-1` if unknown.
    pub pdf_a_level: i32,
    pub title: *mut c_char,
    pub author: *mut c_char,
    pub subject: *mut c_char,
    pub creator: *mut c_char,
    pub producer: *mut c_char,
    pub creation_date: *mut c_char,
    pub error_message: *mut c_char,
}

// ── Opaque handle ────────────────────────────────────────────────────

/// Opaque handle to a configured PDF/A converter.
pub struct PdfAConverter {
    inner: Box<dyn Converter>,
}

type PdfAConverterPtr = *mut PdfAConverter;
type PdfAConversionOptionsPtr = *const PdfAConversionOptions;
type PdfAConversionResultPtr = *mut PdfAConversionResult;
type PdfAValidationResultPtr = *mut PdfAValidationResult;
type PdfAInfoResultPtr = *mut PdfAInfoResult;

// ── Helpers ──────────────────────────────────────────────────────────

fn level_from_c(level: i32) -> Option<PdfALevel> {
    match level {
        0 => Some(PdfALevel::PdfA1b),
        1 => Some(PdfALevel::PdfA1a),
        2 => Some(PdfALevel::PdfA2b),
        3 => Some(PdfALevel::PdfA2a),
        4 => Some(PdfALevel::PdfA2u),
        5 => Some(PdfALevel::PdfA3b),
        6 => Some(PdfALevel::PdfA3a),
        7 => Some(PdfALevel::PdfA3u),
        _ => None,
    }
}

fn level_to_c(level: PdfALevel) -> i32 {
    match level {
        PdfALevel::PdfA1b => 0,
        PdfALevel::PdfA1a => 1,
        PdfALevel::PdfA2b => 2,
        PdfALevel::PdfA2a => 3,
        PdfALevel::PdfA2u => 4,
        PdfALevel::PdfA3b => 5,
        PdfALevel::PdfA3a => 6,
        PdfALevel::PdfA3u => 7,
    }
}

unsafe fn opt_string_c_to_rust(s: *const c_char) -> Option<String> {
    if s.is_null() {
        None
    } else {
        CStr::from_ptr(s).to_str().ok().map(|s| s.to_string())
    }
}

#[cfg(unix)]
fn path_from_c(ptr: *const c_char) -> Option<PathBuf> {
    if ptr.is_null() {
        return None;
    }
    use std::os::unix::ffi::OsStrExt;
    let bytes = unsafe { CStr::from_ptr(ptr) }.to_bytes();
    Some(PathBuf::from(std::ffi::OsStr::from_bytes(bytes)))
}

#[cfg(not(unix))]
fn path_from_c(ptr: *const c_char) -> Option<PathBuf> {
    if ptr.is_null() {
        return None;
    }
    let value = unsafe { CStr::from_ptr(ptr) }.to_str().ok()?;
    Some(PathBuf::from(value))
}

fn make_string(s: &str) -> *mut c_char {
    if s.is_empty() {
        return ptr::null_mut();
    }
    CString::new(s).unwrap_or_else(|_| CString::new("<invalid>").unwrap()).into_raw()
}

fn free_string(s: *mut c_char) {
    if !s.is_null() {
        unsafe {
            drop(CString::from_raw(s));
        }
    }
}

// ── API ──────────────────────────────────────────────────────────────

/// Return the version of the underlying library.
///
/// The returned string must be freed with `pdfa_free_string`.
#[no_mangle]
pub extern "C" fn pdfa_converter_version() -> *mut c_char {
    catch_unwind(|| make_string(env!("CARGO_PKG_VERSION"))).unwrap_or(ptr::null_mut())
}

/// Free a string allocated by any `pdfa_converter_*` function.
#[no_mangle]
pub extern "C" fn pdfa_free_string(s: *mut c_char) {
    free_string(s);
}

/// Create a new converter instance.
///
/// `options` must not be null and `options.level` must be a valid PDF/A level.
/// Returns an opaque pointer that must eventually be freed with
/// `pdfa_converter_free`, or null on failure.
#[no_mangle]
pub extern "C" fn pdfa_converter_new(options: PdfAConversionOptionsPtr) -> PdfAConverterPtr {
    if options.is_null() {
        return ptr::null_mut();
    }

    let created = catch_unwind(AssertUnwindSafe(|| {
        let opts = unsafe { &*options };
        let Some(level) = level_from_c(opts.level) else {
            return ptr::null_mut();
        };

        let color_profile = unsafe { opt_string_c_to_rust(opts.color_profile) };
        let title = unsafe { opt_string_c_to_rust(opts.title) };
        let author = unsafe { opt_string_c_to_rust(opts.author) };
        let subject = unsafe { opt_string_c_to_rust(opts.subject) };
        let creator = unsafe { opt_string_c_to_rust(opts.creator) };
        let ghostscript_path = unsafe { opt_string_c_to_rust(opts.ghostscript_path) };

        let rust_opts = ConversionOptions {
            level,
            validate: opts.validate,
            embed_fonts: opts.embed_fonts,
            compress: opts.compress,
            color_profile,
            title,
            author,
            subject,
            creator,
        };

        let mut converter = GhostscriptConverter::new(rust_opts);
        if let Some(path) = ghostscript_path {
            converter = converter.with_ghostscript_path(path);
        }

        Box::into_raw(Box::new(PdfAConverter { inner: Box::new(converter) }))
    }));

    created.unwrap_or(ptr::null_mut())
}

/// Destroy a converter instance created by `pdfa_converter_new`.
///
/// Passing a null pointer is safe.
#[no_mangle]
pub extern "C" fn pdfa_converter_free(converter: PdfAConverterPtr) {
    if !converter.is_null() {
        let _ = catch_unwind(AssertUnwindSafe(|| unsafe {
            drop(Box::from_raw(converter));
        }));
    }
}

/// Convert a PDF to PDF/A.
///
/// Writes the result into the caller-supplied, zero-initialized `result` struct.
/// The caller must call `pdfa_converter_free_result` when done. Passing a null
/// `result` is a no-op. Null paths are reported as a failed result.
#[no_mangle]
pub extern "C" fn pdfa_converter_convert(
    converter: PdfAConverterPtr,
    input_path: *const c_char,
    output_path: *const c_char,
    result: PdfAConversionResultPtr,
) {
    if result.is_null() {
        return;
    }

    let conv_result = catch_unwind(AssertUnwindSafe(|| {
        if converter.is_null() {
            return ConversionResult::failure(vec!["Invalid converter pointer".into()]);
        }
        let Some(input) = path_from_c(input_path) else {
            return ConversionResult::failure(vec!["Input path is null or invalid".into()]);
        };
        let Some(output) = path_from_c(output_path) else {
            return ConversionResult::failure(vec!["Output path is null or invalid".into()]);
        };

        unsafe { &*converter }
            .inner
            .convert(&input, &output)
            .unwrap_or_else(|e| ConversionResult::failure(vec![e.to_string()]))
    }))
    .unwrap_or_else(|_| ConversionResult::failure(vec!["Internal error during conversion".into()]));

    unsafe {
        *result = PdfAConversionResult {
            success: conv_result.success,
            error_message: make_string(&conv_result.errors.join("; ")),
            output_path: make_string(
                &conv_result.output_path.map(|p| p.display().to_string()).unwrap_or_default(),
            ),
            warnings: make_string(&conv_result.warnings.join("\n")),
        };
    }
}

/// Free strings allocated by `pdfa_converter_convert`.
///
/// Passing a null pointer is safe. String fields are reset to null.
#[no_mangle]
pub extern "C" fn pdfa_converter_free_result(result: PdfAConversionResultPtr) {
    if !result.is_null() {
        unsafe {
            free_string((*result).error_message);
            free_string((*result).output_path);
            free_string((*result).warnings);
            (*result).error_message = ptr::null_mut();
            (*result).output_path = ptr::null_mut();
            (*result).warnings = ptr::null_mut();
        }
    }
}

/// Validate a PDF against a PDF/A level.
///
/// Writes the result into the caller-supplied, zero-initialized `result` struct.
/// The caller must call `pdfa_converter_free_validation_result` when done.
/// Passing a null `result` is a no-op. Null paths are reported as invalid.
#[no_mangle]
pub extern "C" fn pdfa_converter_validate(
    converter: PdfAConverterPtr,
    input_path: *const c_char,
    result: PdfAValidationResultPtr,
) {
    if result.is_null() {
        return;
    }

    let val_result = catch_unwind(AssertUnwindSafe(|| {
        if converter.is_null() {
            return ValidationResult {
                valid: false,
                errors: vec!["Invalid converter pointer".into()],
                warnings: Vec::new(),
                pdf_a_level: None,
            };
        }
        let Some(input) = path_from_c(input_path) else {
            return ValidationResult {
                valid: false,
                errors: vec!["Input path is null or invalid".into()],
                warnings: Vec::new(),
                pdf_a_level: None,
            };
        };

        unsafe { &*converter }.inner.validate(&input).unwrap_or_else(|e| ValidationResult {
            valid: false,
            errors: vec![e.to_string()],
            warnings: Vec::new(),
            pdf_a_level: None,
        })
    }))
    .unwrap_or_else(|_| ValidationResult {
        valid: false,
        errors: vec!["Internal error during validation".into()],
        warnings: Vec::new(),
        pdf_a_level: None,
    });

    unsafe {
        *result = PdfAValidationResult {
            valid: val_result.valid,
            pdf_a_level: val_result.pdf_a_level.map(level_to_c).unwrap_or(-1),
            error_message: make_string(&val_result.errors.join("; ")),
            warnings: make_string(&val_result.warnings.join("\n")),
        };
    }
}

/// Free strings allocated by `pdfa_converter_validate`.
///
/// Passing a null pointer is safe. String fields are reset to null.
#[no_mangle]
pub extern "C" fn pdfa_converter_free_validation_result(result: PdfAValidationResultPtr) {
    if !result.is_null() {
        unsafe {
            free_string((*result).error_message);
            free_string((*result).warnings);
            (*result).error_message = ptr::null_mut();
            (*result).warnings = ptr::null_mut();
        }
    }
}

/// Get metadata about a PDF file.
///
/// Writes the result into the caller-supplied, zero-initialized `result` struct.
/// The caller must call `pdfa_converter_free_info_result` when done. Passing a
/// null `result` is a no-op. Null paths are reported as an error result.
#[no_mangle]
pub extern "C" fn pdfa_converter_info(
    converter: PdfAConverterPtr,
    input_path: *const c_char,
    result: PdfAInfoResultPtr,
) {
    if result.is_null() {
        return;
    }

    let info_result = catch_unwind(AssertUnwindSafe(|| -> Result<PdfInfo, String> {
        if converter.is_null() {
            return Err("Invalid converter pointer".into());
        }
        let Some(input) = path_from_c(input_path) else {
            return Err("Input path is null or invalid".into());
        };
        unsafe { &*converter }.inner.info(&input).map_err(|e| e.to_string())
    }))
    .unwrap_or_else(|_| Err("Internal error while reading PDF information".into()));

    unsafe {
        *result = match info_result {
            Ok(info) => PdfAInfoResult {
                pages: info.pages.map(|p| p as i32).unwrap_or(-1),
                is_encrypted: info.is_encrypted.map(i32::from).unwrap_or(-1),
                pdf_a_level: info.pdf_a_level.map(level_to_c).unwrap_or(-1),
                title: make_string(info.title.as_deref().unwrap_or_default()),
                author: make_string(info.author.as_deref().unwrap_or_default()),
                subject: make_string(info.subject.as_deref().unwrap_or_default()),
                creator: make_string(info.creator.as_deref().unwrap_or_default()),
                producer: make_string(info.producer.as_deref().unwrap_or_default()),
                creation_date: make_string(info.creation_date.as_deref().unwrap_or_default()),
                error_message: ptr::null_mut(),
            },
            Err(e) => PdfAInfoResult {
                pages: -1,
                is_encrypted: -1,
                pdf_a_level: -1,
                title: ptr::null_mut(),
                author: ptr::null_mut(),
                subject: ptr::null_mut(),
                creator: ptr::null_mut(),
                producer: ptr::null_mut(),
                creation_date: ptr::null_mut(),
                error_message: make_string(&e),
            },
        };
    }
}

/// Free strings allocated by `pdfa_converter_info`.
///
/// Passing a null pointer is safe. String fields are reset to null.
#[no_mangle]
pub extern "C" fn pdfa_converter_free_info_result(result: PdfAInfoResultPtr) {
    if !result.is_null() {
        unsafe {
            free_string((*result).title);
            free_string((*result).author);
            free_string((*result).subject);
            free_string((*result).creator);
            free_string((*result).producer);
            free_string((*result).creation_date);
            free_string((*result).error_message);
            (*result).title = ptr::null_mut();
            (*result).author = ptr::null_mut();
            (*result).subject = ptr::null_mut();
            (*result).creator = ptr::null_mut();
            (*result).producer = ptr::null_mut();
            (*result).creation_date = ptr::null_mut();
            (*result).error_message = ptr::null_mut();
        }
    }
}

// ── Tests ────────────────────────────────────────────────────────────

#[cfg(test)]
mod tests {
    use super::*;
    use std::ffi::CString;

    /// Helper: create a PdfAConversionOptions with default values.
    fn default_options() -> PdfAConversionOptions {
        PdfAConversionOptions {
            level: 2, // PDF/A-2b
            validate: false,
            embed_fonts: true,
            compress: true,
            color_profile: ptr::null(),
            title: ptr::null(),
            author: ptr::null(),
            subject: ptr::null(),
            creator: ptr::null(),
            ghostscript_path: ptr::null(),
        }
    }

    fn zeroed_conversion_result() -> PdfAConversionResult {
        unsafe { std::mem::zeroed() }
    }

    fn zeroed_validation_result() -> PdfAValidationResult {
        unsafe { std::mem::zeroed() }
    }

    fn zeroed_info_result() -> PdfAInfoResult {
        unsafe { std::mem::zeroed() }
    }

    #[test]
    fn test_create_and_free() {
        let opts = default_options();
        let conv = pdfa_converter_new(&opts as *const _);
        assert!(!conv.is_null());
        pdfa_converter_free(conv);
    }

    #[test]
    fn test_null_options_returns_null() {
        let conv = pdfa_converter_new(ptr::null());
        assert!(conv.is_null());
    }

    #[test]
    fn test_invalid_level_returns_null() {
        let mut opts = default_options();
        opts.level = 99;
        let conv = pdfa_converter_new(&opts as *const _);
        assert!(conv.is_null());
    }

    #[test]
    fn test_double_free_no_crash() {
        pdfa_converter_free(ptr::null_mut());
    }

    #[test]
    fn test_convert_with_null_converter_returns_error() {
        let input = CString::new("/tmp/in.pdf").unwrap();
        let output = CString::new("/tmp/out.pdf").unwrap();
        let mut result = zeroed_conversion_result();

        pdfa_converter_convert(
            ptr::null_mut(),
            input.as_ptr(),
            output.as_ptr(),
            &mut result as *mut _,
        );

        assert!(!result.success);
        assert!(!result.error_message.is_null());
        pdfa_converter_free_result(&mut result as *mut _);
    }

    #[test]
    fn test_convert_with_null_path_returns_error() {
        let opts = default_options();
        let conv = pdfa_converter_new(&opts as *const _);
        let output = CString::new("/tmp/out.pdf").unwrap();
        let mut result = zeroed_conversion_result();

        pdfa_converter_convert(conv, ptr::null(), output.as_ptr(), &mut result as *mut _);

        assert!(!result.success);
        assert!(!result.error_message.is_null());
        pdfa_converter_free_result(&mut result as *mut _);
        pdfa_converter_free(conv);
    }

    #[test]
    fn test_validate_with_null_path_returns_invalid() {
        let opts = default_options();
        let conv = pdfa_converter_new(&opts as *const _);
        let mut result = zeroed_validation_result();

        pdfa_converter_validate(conv, ptr::null(), &mut result as *mut _);

        assert!(!result.valid);
        assert_eq!(result.pdf_a_level, -1);
        assert!(!result.error_message.is_null());
        pdfa_converter_free_validation_result(&mut result as *mut _);
        pdfa_converter_free(conv);
    }

    #[test]
    fn test_info_with_null_path_returns_error() {
        let opts = default_options();
        let conv = pdfa_converter_new(&opts as *const _);
        let mut result = zeroed_info_result();

        pdfa_converter_info(conv, ptr::null(), &mut result as *mut _);

        assert_eq!(result.pages, -1);
        assert_eq!(result.is_encrypted, -1);
        assert_eq!(result.pdf_a_level, -1);
        assert!(!result.error_message.is_null());
        pdfa_converter_free_info_result(&mut result as *mut _);
        pdfa_converter_free(conv);
    }

    #[test]
    fn test_convert_with_null_result_no_crash() {
        let input = CString::new("/tmp/in.pdf").unwrap();
        let output = CString::new("/tmp/out.pdf").unwrap();
        pdfa_converter_convert(ptr::null_mut(), input.as_ptr(), output.as_ptr(), ptr::null_mut());
    }

    #[test]
    fn test_validate_with_null_result_no_crash() {
        let input = CString::new("/tmp/in.pdf").unwrap();
        pdfa_converter_validate(ptr::null_mut(), input.as_ptr(), ptr::null_mut());
    }

    #[test]
    fn test_info_with_null_result_no_crash() {
        let input = CString::new("/tmp/in.pdf").unwrap();
        pdfa_converter_info(ptr::null_mut(), input.as_ptr(), ptr::null_mut());
    }

    #[test]
    fn test_version_returns_non_null() {
        let version = pdfa_converter_version();
        assert!(!version.is_null());
        unsafe {
            let s = CStr::from_ptr(version);
            assert!(!s.to_str().unwrap().is_empty());
            free_string(version);
        }
    }

    #[test]
    fn test_free_result_multiple_times_no_crash() {
        let mut result = PdfAConversionResult {
            success: false,
            error_message: make_string("test"),
            output_path: make_string("/tmp/out.pdf"),
            warnings: make_string("warning"),
        };
        pdfa_converter_free_result(&mut result as *mut _);
        // Double free: pointers are null now, should be safe.
        pdfa_converter_free_result(&mut result as *mut _);
    }

    #[test]
    fn test_free_validation_result_no_crash() {
        pdfa_converter_free_validation_result(ptr::null_mut());
        let mut result = zeroed_validation_result();
        pdfa_converter_free_validation_result(&mut result as *mut _);
    }

    #[test]
    fn test_free_info_result_no_crash() {
        pdfa_converter_free_info_result(ptr::null_mut());
        let mut result = zeroed_info_result();
        pdfa_converter_free_info_result(&mut result as *mut _);
    }

    #[test]
    fn test_make_string_empty_returns_null() {
        let s = make_string("");
        assert!(s.is_null());
    }

    #[test]
    fn test_make_string_roundtrip() {
        let original = "hello world";
        let ptr = make_string(original);
        assert!(!ptr.is_null());
        unsafe {
            let cstr = CStr::from_ptr(ptr);
            assert_eq!(cstr.to_str().unwrap(), original);
            free_string(ptr);
        }
    }

    #[test]
    fn test_struct_layout() {
        #[cfg(target_pointer_width = "64")]
        {
            // Verify that the C-compatible structs have the expected sizes.
            assert_eq!(std::mem::size_of::<PdfAConversionOptions>(), 56);
            assert_eq!(std::mem::size_of::<PdfAConversionResult>(), 32);
            assert_eq!(std::mem::size_of::<PdfAValidationResult>(), 24);
            assert_eq!(std::mem::size_of::<PdfAInfoResult>(), 72);
        }
        assert_eq!(std::mem::size_of::<i32>(), 4);
    }

    #[test]
    fn test_level_roundtrip() {
        for level in 0..=7 {
            let rust = level_from_c(level).expect("valid level");
            assert_eq!(level_to_c(rust), level);
        }
        assert!(level_from_c(-1).is_none());
        assert!(level_from_c(8).is_none());
    }

    #[test]
    fn test_options_with_strings() {
        let title = CString::new("Test Title").unwrap();
        let author = CString::new("Alice").unwrap();
        let gs_path = CString::new("/usr/bin/gs").unwrap();

        let opts = PdfAConversionOptions {
            level: 2,
            validate: true,
            embed_fonts: false,
            compress: false,
            color_profile: ptr::null(),
            title: title.as_ptr(),
            author: author.as_ptr(),
            subject: ptr::null(),
            creator: ptr::null(),
            ghostscript_path: gs_path.as_ptr(),
        };

        let conv = pdfa_converter_new(&opts as *const _);
        assert!(!conv.is_null());
        pdfa_converter_free(conv);
    }
}

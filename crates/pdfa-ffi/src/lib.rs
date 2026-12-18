//! C-compatible FFI for the PDF/A converter.
//!
//! # Memory model
//!
//! - `PdfAConverter` is opaque; the caller receives an opaque pointer.
//! - Results are written into caller-supplied structs.
//! - Allocated strings are freed via the corresponding `free_*` function.
//! - Null pointers are accepted as "no value" for input and handled safely.

use std::ffi::{CStr, CString};
use std::os::raw::c_char;
use std::ptr;

use pdfa_core::{
    options::ConversionOptions,
    types::{ConversionResult, PdfALevel, ValidationResult},
    Converter,
};
use pdfa_ghostscript::GhostscriptConverter;

// ── C-compatible types ───────────────────────────────────────────────

/// PDF/A conformance level (mirror of `PdfALevel`).
#[derive(Copy, Clone)]
#[repr(C)]
pub enum PdfALevelC {
    PdfA1b = 0,
    PdfA1a = 1,
    PdfA2b = 2,
    PdfA2a = 3,
    PdfA2u = 4,
    PdfA3b = 5,
    PdfA3a = 6,
    PdfA3u = 7,
}

/// Options passed to `pdfa_converter_new`.
#[repr(C)]
pub struct PdfAConversionOptions {
    pub level: PdfALevelC,
    pub validate: bool,
    pub embed_fonts: bool,
    pub compress: bool,
    pub color_profile: *const c_char,
    pub title: *const c_char,
    pub author: *const c_char,
    pub subject: *const c_char,
    pub creator: *const c_char,
}

/// Result of a conversion operation.
///
/// The caller must call `pdfa_converter_free_result` to release
/// the allocated string fields.
#[repr(C)]
pub struct PdfAConversionResult {
    pub success: bool,
    pub error_message: *mut c_char,
    pub output_path: *mut c_char,
}

/// Result of a validation operation.
///
/// The caller must call `pdfa_converter_free_validation_result` to
/// release the allocated string field.
#[repr(C)]
pub struct PdfAValidationResult {
    pub valid: bool,
    pub error_message: *mut c_char,
}

/// Metadata about a PDF file.
///
/// The caller must call `pdfa_converter_free_info_result` to release
/// the allocated string fields.
#[repr(C)]
pub struct PdfAInfoResult {
    pub pages: i32,
    pub has_title: bool,
    pub title: *mut c_char,
    pub has_author: bool,
    pub author: *mut c_char,
    pub error_message: *mut c_char,
}

// ── Opaque handle ────────────────────────────────────────────────────

struct PdfAConverter {
    inner: Box<dyn Converter>,
}

type PdfAConverterPtr = *mut PdfAConverter;
type PdfAConversionOptionsPtr = *const PdfAConversionOptions;
type PdfAConversionResultPtr = *mut PdfAConversionResult;
type PdfAValidationResultPtr = *mut PdfAValidationResult;
type PdfAInfoResultPtr = *mut PdfAInfoResult;

// ── Helpers ──────────────────────────────────────────────────────────

fn pdfa_level_c_to_rust(level: PdfALevelC) -> PdfALevel {
    match level {
        PdfALevelC::PdfA1b => PdfALevel::PdfA1b,
        PdfALevelC::PdfA1a => PdfALevel::PdfA1a,
        PdfALevelC::PdfA2b => PdfALevel::PdfA2b,
        PdfALevelC::PdfA2a => PdfALevel::PdfA2a,
        PdfALevelC::PdfA2u => PdfALevel::PdfA2u,
        PdfALevelC::PdfA3b => PdfALevel::PdfA3b,
        PdfALevelC::PdfA3a => PdfALevel::PdfA3a,
        PdfALevelC::PdfA3u => PdfALevel::PdfA3u,
    }
}

fn pdfa_level_rust_to_c(level: PdfALevel) -> PdfALevelC {
    match level {
        PdfALevel::PdfA1b => PdfALevelC::PdfA1b,
        PdfALevel::PdfA1a => PdfALevelC::PdfA1a,
        PdfALevel::PdfA2b => PdfALevelC::PdfA2b,
        PdfALevel::PdfA2a => PdfALevelC::PdfA2a,
        PdfALevel::PdfA2u => PdfALevelC::PdfA2u,
        PdfALevel::PdfA3b => PdfALevelC::PdfA3b,
        PdfALevel::PdfA3a => PdfALevelC::PdfA3a,
        PdfALevel::PdfA3u => PdfALevelC::PdfA3u,
    }
}

unsafe fn opt_string_c_to_rust(s: *const c_char) -> Option<String> {
    if s.is_null() {
        None
    } else {
        CStr::from_ptr(s).to_str().ok().map(|s| s.to_string())
    }
}

fn make_string(s: &str) -> *mut c_char {
    if s.is_empty() {
        return ptr::null_mut();
    }
    CString::new(s)
        .unwrap_or_else(|_| CString::new("<invalid>").unwrap())
        .into_raw()
}

fn free_string(s: *mut c_char) {
    if !s.is_null() {
        unsafe { drop(CString::from_raw(s)); }
    }
}

// ── API ──────────────────────────────────────────────────────────────

/// Return the version of the underlying library.
///
/// The returned string must be freed with `pdfa_free_string`.
#[no_mangle]
pub extern "C" fn pdfa_converter_version() -> *mut c_char {
    make_string(env!("CARGO_PKG_VERSION"))
}

/// Free a string allocated by any `pdfa_converter_*` function.
#[no_mangle]
pub extern "C" fn pdfa_free_string(s: *mut c_char) {
    free_string(s);
}

/// Create a new converter instance.
///
/// `options` must not be null.  Returns an opaque pointer that must
/// eventually be freed with `pdfa_converter_free`.
#[no_mangle]
pub extern "C" fn pdfa_converter_new(options: PdfAConversionOptionsPtr) -> PdfAConverterPtr {
    if options.is_null() {
        return ptr::null_mut();
    }

    let opts = unsafe { &*options };

    let color_profile = unsafe { opt_string_c_to_rust(opts.color_profile) };
    let title = unsafe { opt_string_c_to_rust(opts.title) };
    let author = unsafe { opt_string_c_to_rust(opts.author) };
    let subject = unsafe { opt_string_c_to_rust(opts.subject) };
    let creator = unsafe { opt_string_c_to_rust(opts.creator) };

    let rust_opts = ConversionOptions {
        level: pdfa_level_c_to_rust(opts.level),
        validate: opts.validate,
        embed_fonts: opts.embed_fonts,
        compress: opts.compress,
        color_profile,
        title,
        author,
        subject,
        creator,
    };

    let converter = GhostscriptConverter::new(rust_opts);
    Box::into_raw(Box::new(PdfAConverter {
        inner: Box::new(converter),
    }))
}

/// Destroy a converter instance created by `pdfa_converter_new`.
#[no_mangle]
pub extern "C" fn pdfa_converter_free(converter: PdfAConverterPtr) {
    if !converter.is_null() {
        unsafe { drop(Box::from_raw(converter)); }
    }
}

/// Convert a PDF to PDF/A.
///
/// Writes the result into the caller-supplied `result` struct.
/// The caller must call `pdfa_converter_free_result` when done.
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

    let input = unsafe { CStr::from_ptr(input_path) }
        .to_str()
        .unwrap_or("");
    let output = unsafe { CStr::from_ptr(output_path) }
        .to_str()
        .unwrap_or("");

    let conv_result = if converter.is_null() {
        Ok(ConversionResult::failure(vec!["Invalid converter pointer".into()]))
    } else {
        unsafe { &mut *converter }
            .inner
            .convert(
                std::path::Path::new(input),
                std::path::Path::new(output),
            )
    };

    let conv_result = conv_result.unwrap_or_else(|e| ConversionResult::failure(vec![e.to_string()]));

    unsafe {
        (*result).success = conv_result.success;
        (*result).error_message = make_string(&conv_result.errors.join("; "));
        (*result).output_path = make_string(
            &conv_result.output_path
                .map(|p| p.display().to_string())
                .unwrap_or_default(),
        );
    }
}

/// Free strings allocated by `pdfa_converter_convert`.
#[no_mangle]
pub extern "C" fn pdfa_converter_free_result(result: PdfAConversionResultPtr) {
    if !result.is_null() {
        unsafe {
            free_string((*result).error_message);
            free_string((*result).output_path);
            (*result).error_message = ptr::null_mut();
            (*result).output_path = ptr::null_mut();
        }
    }
}

/// Validate a PDF against a PDF/A level.
#[no_mangle]
pub extern "C" fn pdfa_converter_validate(
    converter: PdfAConverterPtr,
    input_path: *const c_char,
    result: PdfAValidationResultPtr,
) {
    if result.is_null() {
        return;
    }

    let input = unsafe { CStr::from_ptr(input_path) }
        .to_str()
        .unwrap_or("");

    let val_result = if converter.is_null() {
        Ok(ValidationResult {
            valid: false,
            errors: vec!["Invalid converter pointer".into()],
            warnings: Vec::new(),
            pdf_a_level: None,
        })
    } else {
        unsafe { &mut *converter }
            .inner
            .validate(std::path::Path::new(input))
    };

    let val_result = val_result.unwrap_or_else(|e| ValidationResult {
        valid: false,
        errors: vec![e.to_string()],
        warnings: Vec::new(),
        pdf_a_level: None,
    });

    unsafe {
        (*result).valid = val_result.valid;
        (*result).error_message = make_string(&val_result.errors.join("; "));
    }
}

/// Free strings allocated by `pdfa_converter_validate`.
#[no_mangle]
pub extern "C" fn pdfa_converter_free_validation_result(result: PdfAValidationResultPtr) {
    if !result.is_null() {
        unsafe {
            free_string((*result).error_message);
            (*result).error_message = ptr::null_mut();
        }
    }
}

/// Get metadata about a PDF file.
///
/// Writes the result into the caller-supplied `result` struct.
/// The caller must call `pdfa_converter_free_info_result` when done.
#[no_mangle]
pub extern "C" fn pdfa_converter_info(
    converter: PdfAConverterPtr,
    input_path: *const c_char,
    result: PdfAInfoResultPtr,
) {
    if result.is_null() {
        return;
    }

    let input = unsafe { CStr::from_ptr(input_path) }
        .to_str()
        .unwrap_or("");

    let path = std::path::Path::new(input);

    let info_result = if converter.is_null() {
        Err("Invalid converter pointer".to_string())
    } else {
        unsafe { &mut *converter }
            .inner
            .info(path)
            .map_err(|e| e.to_string())
    };

    match info_result {
        Ok(info) => {
            unsafe {
                (*result).pages = info.pages.map(|p| p as i32).unwrap_or(-1);
                (*result).has_title = info.title.is_some();
                (*result).title = make_string(info.title.as_deref().unwrap_or_default());
                (*result).has_author = info.author.is_some();
                (*result).author = make_string(info.author.as_deref().unwrap_or_default());
                (*result).error_message = ptr::null_mut();
            }
        }
        Err(e) => {
            unsafe {
                (*result).pages = -1;
                (*result).has_title = false;
                (*result).title = ptr::null_mut();
                (*result).has_author = false;
                (*result).author = ptr::null_mut();
                (*result).error_message = make_string(&e);
            }
        }
    }
}

/// Free strings allocated by `pdfa_converter_info`.
#[no_mangle]
pub extern "C" fn pdfa_converter_free_info_result(result: PdfAInfoResultPtr) {
    if !result.is_null() {
        unsafe {
            free_string((*result).title);
            free_string((*result).author);
            free_string((*result).error_message);
            (*result).title = ptr::null_mut();
            (*result).author = ptr::null_mut();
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
    unsafe fn default_options() -> PdfAConversionOptions {
        PdfAConversionOptions {
            level: PdfALevelC::PdfA2b,
            validate: false,
            embed_fonts: true,
            compress: true,
            color_profile: ptr::null(),
            title: ptr::null(),
            author: ptr::null(),
            subject: ptr::null(),
            creator: ptr::null(),
        }
    }

    #[test]
    fn test_create_and_free() {
        unsafe {
            let opts = default_options();
            let conv = pdfa_converter_new(&opts as *const _);
            assert!(!conv.is_null());
            pdfa_converter_free(conv);
        }
    }

    #[test]
    fn test_null_options_returns_null() {
        let conv = pdfa_converter_new(ptr::null());
        assert!(conv.is_null());
    }

    #[test]
    fn test_double_free_no_crash() {
        pdfa_converter_free(ptr::null_mut());
    }

    #[test]
    fn test_convert_with_null_converter_returns_error() {
        unsafe {
            let input = CString::new("/tmp/in.pdf").unwrap();
            let output = CString::new("/tmp/out.pdf").unwrap();
            let mut result = PdfAConversionResult {
                success: false,
                error_message: ptr::null_mut(),
                output_path: ptr::null_mut(),
            };

            pdfa_converter_convert(
                ptr::null_mut(),
                input.as_ptr(),
                output.as_ptr(),
                &mut result as *mut _,
            );

            assert!(!result.success);
            pdfa_converter_free_result(&mut result as *mut _);
        }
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
        unsafe {
            let mut result = PdfAConversionResult {
                success: false,
                error_message: make_string("test"),
                output_path: make_string("/tmp/out.pdf"),
            };
            pdfa_converter_free_result(&mut result as *mut _);
            // Double free: pointers are null now, should be safe.
            pdfa_converter_free_result(&mut result as *mut _);
        }
    }

    #[test]
    fn test_free_validation_result_no_crash() {
        pdfa_converter_free_validation_result(ptr::null_mut());
    }

    #[test]
    fn test_free_info_result_no_crash() {
        pdfa_converter_free_info_result(ptr::null_mut());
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
        // Verify that the C-compatible structs have the expected sizes.
        assert_eq!(
            std::mem::size_of::<PdfAConversionOptions>(),
            std::mem::size_of::<i32>() // level
                + std::mem::size_of::<bool>() * 3 // validate + embed_fonts + compress
                + 1 // padding for 8-byte alignment
                + std::mem::size_of::<*const c_char>() * 5 // 5 string pointers
        );
        assert_eq!(std::mem::size_of::<PdfAConversionResult>(), 24); // bool + 2 pointers
        assert_eq!(std::mem::size_of::<PdfAValidationResult>(), 16); // bool + 1 pointer
        assert_eq!(std::mem::size_of::<PdfALevelC>(), std::mem::size_of::<i32>());
    }

    #[test]
    fn test_level_roundtrip() {
        let levels = [
            PdfALevelC::PdfA1b,
            PdfALevelC::PdfA1a,
            PdfALevelC::PdfA2b,
            PdfALevelC::PdfA2a,
            PdfALevelC::PdfA2u,
            PdfALevelC::PdfA3b,
            PdfALevelC::PdfA3a,
            PdfALevelC::PdfA3u,
        ];

        for &c_level in &levels {
            let rust = pdfa_level_c_to_rust(c_level);
            let back = super::pdfa_level_rust_to_c(rust);
            assert_eq!(c_level as i32, back as i32);
        }
    }

    #[test]
    fn test_options_with_strings() {
        unsafe {
            let title = CString::new("Test Title").unwrap();
            let author = CString::new("Alice").unwrap();

            let opts = PdfAConversionOptions {
                level: PdfALevelC::PdfA2b,
                validate: true,
                embed_fonts: false,
                compress: false,
                color_profile: ptr::null(),
                title: title.as_ptr(),
                author: author.as_ptr(),
                subject: ptr::null(),
                creator: ptr::null(),
            };

            let conv = pdfa_converter_new(&opts as *const _);
            assert!(!conv.is_null());
            pdfa_converter_free(conv);
        }
    }
}
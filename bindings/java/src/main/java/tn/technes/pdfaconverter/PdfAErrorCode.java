package tn.technes.pdfaconverter;

/**
 * Stable categories for {@link PdfAException} failures.
 */
public enum PdfAErrorCode {
    /** Input path does not exist or is not a regular file. */
    INPUT_NOT_FOUND,
    /** Input exceeds a configured size limit. */
    INPUT_TOO_LARGE,
    /** Input or output PDF cannot be parsed. */
    INVALID_PDF,
    /** Output exceeds a configured size limit. */
    OUTPUT_TOO_LARGE,
    /** Output directory or path cannot be used. */
    OUTPUT_NOT_WRITABLE,
    /** Invalid or inconsistent conversion options or ICC profile. */
    CONFIGURATION,
    /** Ghostscript executable could not be found. */
    GHOSTSCRIPT_NOT_FOUND,
    /** Ghostscript exceeded the configured timeout. */
    GHOSTSCRIPT_TIMEOUT,
    /** Ghostscript failed to launch or returned an error. */
    GHOSTSCRIPT_FAILED,
    /** Filesystem or process I/O failed. */
    IO,
    /** Unexpected internal failure. */
    INTERNAL,
    /** Failure category is not classified. */
    UNKNOWN
}

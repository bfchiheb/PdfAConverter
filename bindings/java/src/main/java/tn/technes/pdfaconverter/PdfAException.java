package tn.technes.pdfaconverter;

/**
 * Exception thrown when a PDF/A operation fails or the native library cannot
 * be loaded.
 */
public class PdfAException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    /**
     * Creates an exception with the given message.
     *
     * @param message description of the failure
     */
    public PdfAException(String message) {
        super(message);
    }

    /**
     * Creates an exception with the given message and cause.
     *
     * @param message description of the failure
     * @param cause underlying cause
     */
    public PdfAException(String message, Throwable cause) {
        super(message, cause);
    }
}

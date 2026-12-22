package tn.technes.pdfaconverter;

import java.util.Objects;

/**
 * Exception thrown when a PDF/A operation fails.
 */
public class PdfAException extends RuntimeException {
    private static final long serialVersionUID = 1L;
    private final PdfAErrorCode errorCode;

    /**
     * Creates an exception with the given message and an {@link PdfAErrorCode#UNKNOWN} code.
     *
     * @param message description of the failure
     */
    public PdfAException(String message) {
        this(PdfAErrorCode.UNKNOWN, message, null);
    }

    /**
     * Creates an exception with the given message and cause and an
     * {@link PdfAErrorCode#UNKNOWN} code.
     *
     * @param message description of the failure
     * @param cause underlying cause
     */
    public PdfAException(String message, Throwable cause) {
        this(PdfAErrorCode.UNKNOWN, message, cause);
    }

    /**
     * Creates an exception with a stable error category and message.
     *
     * @param errorCode failure category, or {@link PdfAErrorCode#UNKNOWN} when {@code null}
     * @param message description of the failure
     */
    public PdfAException(PdfAErrorCode errorCode, String message) {
        this(errorCode, message, null);
    }

    /**
     * Creates an exception with a stable error category, message and cause.
     *
     * @param errorCode failure category, or {@link PdfAErrorCode#UNKNOWN} when {@code null}
     * @param message description of the failure
     * @param cause underlying cause
     */
    public PdfAException(PdfAErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = Objects.requireNonNull(errorCode, "errorCode");
    }

    /**
     * Returns the failure category.
     *
     * @return error code, never {@code null}
     */
    public PdfAErrorCode errorCode() {
        return errorCode;
    }
}

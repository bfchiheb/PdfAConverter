package ai.pdfa;

public class PdfAException extends RuntimeException {
    public PdfAException(String message) {
        super(message);
    }

    public PdfAException(String message, Throwable cause) {
        super(message, cause);
    }

    static PdfAException fromNative(String errorMessage) {
        return new PdfAException(errorMessage != null ? errorMessage : "Unknown error");
    }
}

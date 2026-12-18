package tn.technes.pdfaconverter;

import java.util.Objects;

/**
 * Outcome of validating a PDF against PDF/A.
 *
 * <p>A non-compliant file is reported as {@code valid() == false} rather than
 * by throwing an exception.
 */
public final class ValidationResult {
    private final boolean valid;
    private final String errorMessage;

    ValidationResult(boolean valid, String errorMessage) {
        this.valid = valid;
        this.errorMessage = errorMessage;
    }

    /**
     * Returns whether the PDF is compliant.
     *
     * @return {@code true} if the PDF is considered compliant
     */
    public boolean valid() {
        return valid;
    }

    /**
     * Returns validation error details.
     *
     * @return error description, or {@code null} if no error was reported
     */
    public String errorMessage() {
        return errorMessage;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ValidationResult that = (ValidationResult) o;
        return valid == that.valid && Objects.equals(errorMessage, that.errorMessage);
    }

    @Override
    public int hashCode() {
        return Objects.hash(valid, errorMessage);
    }

    @Override
    public String toString() {
        return "ValidationResult[valid=" + valid + ", errorMessage=" + errorMessage + "]";
    }
}

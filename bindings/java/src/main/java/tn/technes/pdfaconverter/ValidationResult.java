package tn.technes.pdfaconverter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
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
    private final List<String> warnings;
    private final PdfALevel pdfALevel;

    ValidationResult(boolean valid, String errorMessage, List<String> warnings,
                     PdfALevel pdfALevel) {
        this.valid = valid;
        this.errorMessage = errorMessage;
        this.warnings = Collections.unmodifiableList(new ArrayList<>(warnings));
        this.pdfALevel = pdfALevel;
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

    /**
     * Returns warnings reported during validation.
     *
     * @return unmodifiable list of warnings, empty if there were none
     */
    public List<String> warnings() {
        return warnings;
    }

    /**
     * Returns the PDF/A level associated with the validation result.
     *
     * @return PDF/A level, or {@code null} if none was reported
     */
    public PdfALevel pdfALevel() {
        return pdfALevel;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ValidationResult that = (ValidationResult) o;
        return valid == that.valid
            && Objects.equals(errorMessage, that.errorMessage)
            && Objects.equals(warnings, that.warnings)
            && pdfALevel == that.pdfALevel;
    }

    @Override
    public int hashCode() {
        return Objects.hash(valid, errorMessage, warnings, pdfALevel);
    }

    @Override
    public String toString() {
        return "ValidationResult[valid=" + valid
            + ", errorMessage=" + errorMessage
            + ", warnings=" + warnings
            + ", pdfALevel=" + pdfALevel + "]";
    }
}

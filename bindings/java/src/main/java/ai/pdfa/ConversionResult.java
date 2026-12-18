package ai.pdfa;

import java.util.Objects;

public final class ConversionResult {
    private final boolean success;
    private final String errorMessage;
    private final String outputPath;

    public ConversionResult(boolean success, String errorMessage, String outputPath) {
        this.success = success;
        this.errorMessage = errorMessage;
        this.outputPath = outputPath;
    }

    public boolean success() {
        return success;
    }

    public String errorMessage() {
        return errorMessage;
    }

    public String outputPath() {
        return outputPath;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ConversionResult that = (ConversionResult) o;
        return success == that.success
            && Objects.equals(errorMessage, that.errorMessage)
            && Objects.equals(outputPath, that.outputPath);
    }

    @Override
    public int hashCode() {
        return Objects.hash(success, errorMessage, outputPath);
    }

    @Override
    public String toString() {
        return "ConversionResult[success=" + success
            + ", errorMessage=" + errorMessage
            + ", outputPath=" + outputPath + "]";
    }
}

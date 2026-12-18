package tn.technes.pdfaconverter;

import java.util.Objects;

/**
 * Result of a successful PDF/A conversion.
 */
public final class ConversionResult {
    private final String outputPath;

    ConversionResult(String outputPath) {
        this.outputPath = Objects.requireNonNull(outputPath, "outputPath");
    }

    /**
     * Returns the path of the converted file.
     *
     * @return output path reported by the native backend
     */
    public String outputPath() {
        return outputPath;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ConversionResult that = (ConversionResult) o;
        return Objects.equals(outputPath, that.outputPath);
    }

    @Override
    public int hashCode() {
        return Objects.hash(outputPath);
    }

    @Override
    public String toString() {
        return "ConversionResult[outputPath=" + outputPath + "]";
    }
}

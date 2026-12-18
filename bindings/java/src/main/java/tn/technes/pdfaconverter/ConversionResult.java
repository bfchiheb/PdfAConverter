package tn.technes.pdfaconverter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Result of a successful PDF/A conversion.
 */
public final class ConversionResult {
    private final String outputPath;
    private final List<String> warnings;

    ConversionResult(String outputPath, List<String> warnings) {
        this.outputPath = Objects.requireNonNull(outputPath, "outputPath");
        this.warnings = Collections.unmodifiableList(new ArrayList<>(warnings));
    }

    /**
     * Returns the path of the converted file.
     *
     * @return output path reported by the native backend
     */
    public String outputPath() {
        return outputPath;
    }

    /**
     * Returns warnings reported during conversion.
     *
     * @return unmodifiable list of warnings, empty if there were none
     */
    public List<String> warnings() {
        return warnings;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ConversionResult that = (ConversionResult) o;
        return Objects.equals(outputPath, that.outputPath)
            && Objects.equals(warnings, that.warnings);
    }

    @Override
    public int hashCode() {
        return Objects.hash(outputPath, warnings);
    }

    @Override
    public String toString() {
        return "ConversionResult[outputPath=" + outputPath
            + ", warnings=" + warnings + "]";
    }
}

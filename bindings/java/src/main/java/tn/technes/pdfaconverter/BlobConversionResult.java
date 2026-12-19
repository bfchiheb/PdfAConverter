package tn.technes.pdfaconverter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Result of a successful in-memory PDF/A conversion.
 *
 * <p>The converted PDF is held in memory as a byte array. Accessing
 * {@link #data()} returns a defensive copy.
 */
public final class BlobConversionResult {
    private final byte[] data;
    private final List<String> warnings;

    BlobConversionResult(byte[] data, List<String> warnings) {
        this.data = Objects.requireNonNull(data, "data").clone();
        this.warnings = Collections.unmodifiableList(new ArrayList<>(warnings));
    }

    /**
     * Returns the converted PDF bytes.
     *
     * @return a copy of the converted PDF document bytes
     */
    public byte[] data() {
        return data.clone();
    }

    /**
     * Returns the size of the converted PDF in bytes.
     *
     * @return number of bytes in the converted document
     */
    public int size() {
        return data.length;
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
        BlobConversionResult that = (BlobConversionResult) o;
        return Arrays.equals(data, that.data)
            && Objects.equals(warnings, that.warnings);
    }

    @Override
    public int hashCode() {
        int result = Objects.hash(warnings);
        result = 31 * result + Arrays.hashCode(data);
        return result;
    }

    @Override
    public String toString() {
        return "BlobConversionResult[size=" + data.length
            + ", warnings=" + warnings + "]";
    }
}

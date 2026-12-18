package tn.technes.pdfaconverter;

/**
 * PDF/A conformance levels supported by the converter.
 */
public enum PdfALevel {
    /** PDF/A-1b: basic conformance, level 1. */
    PDFA_1B(0),
    /** PDF/A-1a: accessible conformance, level 1. */
    PDFA_1A(1),
    /** PDF/A-2b: basic conformance, level 2. */
    PDFA_2B(2),
    /** PDF/A-2a: accessible conformance, level 2. */
    PDFA_2A(3),
    /** PDF/A-2u: Unicode conformance, level 2. */
    PDFA_2U(4),
    /** PDF/A-3b: basic conformance, level 3. */
    PDFA_3B(5),
    /** PDF/A-3a: accessible conformance, level 3. */
    PDFA_3A(6),
    /** PDF/A-3u: Unicode conformance, level 3. */
    PDFA_3U(7);

    final int nativeValue;

    PdfALevel(int nativeValue) {
        this.nativeValue = nativeValue;
    }

    static PdfALevel fromNative(int value) {
        for (PdfALevel level : values()) {
            if (level.nativeValue == value) {
                return level;
            }
        }
        throw new IllegalArgumentException("Unknown PDF/A level: " + value);
    }
}

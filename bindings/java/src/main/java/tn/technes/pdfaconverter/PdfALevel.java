package tn.technes.pdfaconverter;

/**
 * PDF/A conformance levels.
 */
public enum PdfALevel {
    /** PDF/A-1b: basic conformance, level 1. */
    PDFA_1B("1", "B"),
    /** PDF/A-1a: accessible conformance, level 1. */
    PDFA_1A("1", "A"),
    /** PDF/A-2b: basic conformance, level 2. */
    PDFA_2B("2", "B"),
    /** PDF/A-2a: accessible conformance, level 2. */
    PDFA_2A("2", "A"),
    /** PDF/A-2u: Unicode conformance, level 2. */
    PDFA_2U("2", "U"),
    /** PDF/A-3b: basic conformance, level 3. */
    PDFA_3B("3", "B"),
    /** PDF/A-3a: accessible conformance, level 3. */
    PDFA_3A("3", "A"),
    /** PDF/A-3u: Unicode conformance, level 3. */
    PDFA_3U("3", "U");

    private final String part;
    private final String conformance;

    PdfALevel(String part, String conformance) {
        this.part = part;
        this.conformance = conformance;
    }

    String pdfaPart() {
        return part;
    }

    String pdfaConformance() {
        return conformance;
    }

    boolean isGhostscriptSupported() {
        return this == PDFA_1B || this == PDFA_2B || this == PDFA_3B;
    }

    static PdfALevel fromPdfAId(String part, String conformance) {
        if (part == null || conformance == null) {
            return null;
        }
        String normalizedPart = part.trim();
        String normalizedConformance = conformance.trim().toUpperCase(java.util.Locale.ROOT);
        for (PdfALevel level : values()) {
            if (level.part.equals(normalizedPart)
                && level.conformance.equals(normalizedConformance)) {
                return level;
            }
        }
        return null;
    }
}

package ai.pdfa;

public enum PdfALevel {
    PDFA_1B(0),
    PDFA_1A(1),
    PDFA_2B(2),
    PDFA_2A(3),
    PDFA_2U(4),
    PDFA_3B(5),
    PDFA_3A(6),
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

package tn.technes.pdfaconverter.spring.autoconfigure;

import org.springframework.core.convert.converter.Converter;
import tn.technes.pdfaconverter.PdfALevel;

import java.util.Locale;

/**
 * Converts PDF/A level property values to {@link PdfALevel}.
 */
final class PdfALevelConverter implements Converter<String, PdfALevel> {

    @Override
    public PdfALevel convert(String source) {
        if (source == null) {
            throw new IllegalArgumentException("PDF/A level must not be null");
        }

        String normalized = source.trim().toLowerCase(Locale.ROOT)
            .replace("/", "")
            .replace("-", "")
            .replace("_", "");

        switch (normalized) {
            case "1b":
            case "pdfa1b":
                return PdfALevel.PDFA_1B;
            case "2b":
            case "pdfa2b":
                return PdfALevel.PDFA_2B;
            case "3b":
            case "pdfa3b":
                return PdfALevel.PDFA_3B;
            default:
                throw new IllegalArgumentException(
                    "Unsupported PDF/A level '" + source
                        + "'. Supported levels: 1b, 2b, 3b.");
        }
    }
}

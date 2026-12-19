package tn.technes.pdfaconverter.example;

import tn.technes.pdfaconverter.ConversionResult;
import tn.technes.pdfaconverter.InfoResult;
import tn.technes.pdfaconverter.PdfAConverter;
import tn.technes.pdfaconverter.PdfAException;
import tn.technes.pdfaconverter.PdfALevel;

import java.nio.file.Path;
import java.util.Locale;

/**
 * Runnable example: convert a PDF to PDF/A and print basic output information.
 *
 * <p>Usage: {@code ConvertExample <input.pdf> <output.pdf> [1b|2b|3b]}
 */
public final class ConvertExample {
    private ConvertExample() {
    }

    public static void main(String[] args) {
        if (args.length < 2 || args.length > 3) {
            System.err.println("Usage: ConvertExample <input.pdf> <output.pdf> [1b|2b|3b]");
            System.exit(2);
            return;
        }

        PdfALevel level;
        try {
            level = args.length == 3 ? parseLevel(args[2]) : PdfALevel.PDFA_2B;
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(2);
            return;
        }

        Path input = Path.of(args[0]);
        Path output = Path.of(args[1]);

        PdfAConverter.Builder builder = PdfAConverter.builder()
            .level(level)
            .embedFonts(true)
            .compress(true);

        String ghostscriptPath = System.getenv("GS_PATH");
        if (ghostscriptPath != null && !ghostscriptPath.isBlank()) {
            builder.ghostscriptPath(Path.of(ghostscriptPath));
        }

        try (PdfAConverter converter = builder.build()) {
            ConversionResult result = converter.convert(input, output);
            InfoResult info = converter.info(output);

            System.out.println("Converted: " + result.outputPath());
            System.out.println("Pages: " + info.pages());
            if (info.title() != null) {
                System.out.println("Title: " + info.title());
            }
            if (info.author() != null) {
                System.out.println("Author: " + info.author());
            }
            if (info.pdfALevel() != null) {
                System.out.println("PDF/A level: " + info.pdfALevel());
            }
            for (String warning : result.warnings()) {
                System.out.println("Warning: " + warning);
            }
        } catch (PdfAException e) {
            System.err.println("Conversion failed: " + e.getMessage());
            System.exit(1);
        }
    }

    private static PdfALevel parseLevel(String value) {
        switch (value.trim().toLowerCase(Locale.ROOT)) {
            case "1b":
                return PdfALevel.PDFA_1B;
            case "2b":
                return PdfALevel.PDFA_2B;
            case "3b":
                return PdfALevel.PDFA_3B;
            default:
                throw new IllegalArgumentException(
                    "Unsupported level '" + value + "'. Supported levels: 1b, 2b, 3b.");
        }
    }
}

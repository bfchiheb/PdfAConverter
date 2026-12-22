package tn.technes.pdfaconverter.conformance;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.verapdf.core.EncryptedPdfException;
import org.verapdf.core.ModelParsingException;
import org.verapdf.core.ValidationException;
import org.verapdf.gf.foundry.VeraGreenfieldFoundryProvider;
import org.verapdf.pdfa.Foundries;
import org.verapdf.pdfa.PDFAParser;
import org.verapdf.pdfa.PDFAValidator;
import org.verapdf.pdfa.flavours.PDFAFlavour;
import org.verapdf.pdfa.results.ValidationResult;
import tn.technes.pdfaconverter.BlobConversionResult;
import tn.technes.pdfaconverter.ConversionResult;
import tn.technes.pdfaconverter.PdfAConverter;
import tn.technes.pdfaconverter.PdfALevel;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfAConformanceTest {
    private static Path complexFixture;
    private static Path devExampleFixture;

    @BeforeAll
    static void setUp() {
        VeraGreenfieldFoundryProvider.initialise();
        complexFixture = Path.of("..", "examples", "java-integration", "src", "test", "resources",
            "complex-test.pdf");
        devExampleFixture = Path.of("..", "examples", "java-integration", "src", "test", "resources",
            "dev-example.pdf");
        assertTrue(Files.isRegularFile(complexFixture), "fixture not found: " + complexFixture);
        assertTrue(Files.isRegularFile(devExampleFixture), "fixture not found: " + devExampleFixture);
    }

    @Test
    void convertsComplexPdfToConformantLevels(@TempDir Path tempDir) throws Exception {
        String[][] levels = {
            {"1b", PdfALevel.PDFA_1B.name()},
            {"2b", PdfALevel.PDFA_2B.name()},
            {"3b", PdfALevel.PDFA_3B.name()}
        };
        for (String[] item : levels) {
            PdfALevel level = PdfALevel.valueOf(item[1]);
            Path output = tempDir.resolve("complex-" + item[0] + ".pdf");
            try (PdfAConverter converter = PdfAConverter.builder().level(level).build()) {
                ConversionResult result = converter.convert(complexFixture, output);
                assertTrue(Files.size(output) > 1000, result.outputPath());
            }
            assertConformant(output, item[0]);
        }
    }

    @Test
    void validatesDownsamplingCompressionAndMetadata(@TempDir Path tempDir) throws Exception {
        Path output = tempDir.resolve("options-2b.pdf");
        try (PdfAConverter converter = PdfAConverter.builder()
            .level(PdfALevel.PDFA_2B)
            .embedFonts(true)
            .compress(false)
            .downsampleImages(true)
            .imageDpi(200)
            .title("Conformance Test")
            .author("PDF/A Converter")
            .subject("veraPDF validation")
            .creator("JUnit")
            .build()) {
            converter.convert(devExampleFixture, output);
        }
        assertConformant(output, "2b");
    }

    @Test
    void validatesInMemoryBlobConversion(@TempDir Path tempDir) throws Exception {
        Path output = tempDir.resolve("blob-3b.pdf");
        try (PdfAConverter converter = PdfAConverter.builder()
            .level(PdfALevel.PDFA_3B)
            .title("Blob Conformance")
            .build()) {
            BlobConversionResult result = converter.convert(Files.readAllBytes(devExampleFixture));
            assertTrue(result.size() > 1000);
            Files.write(output, result.data());
        }
        assertConformant(output, "3b");
    }

    @Test
    void negativeControlNonPdfAInputFails(@TempDir Path tempDir) throws Exception {
        ValidationResult result = validate(complexFixture, "2b");
        assertFalse(result.isCompliant(),
            "Plain source PDF unexpectedly validated as PDF/A-2b");
    }

    private static void assertConformant(Path output, String flavour)
        throws IOException, ValidationException, ModelParsingException, EncryptedPdfException {
        ValidationResult result = validate(output, flavour);
        assertTrue(result.isCompliant(),
            () -> "Not PDF/A-" + flavour + " compliant: " + result.getTestAssertions());
        assertTrue(autoDetectedValidationIsCompliant(output),
            "Automatic PDF/A flavour validation failed for " + output);
    }

    private static ValidationResult validate(Path pdf, String flavour)
        throws IOException, ValidationException, ModelParsingException, EncryptedPdfException {
        PDFAFlavour pdfaFlavour = PDFAFlavour.fromString(flavour);
        try (InputStream input = Files.newInputStream(pdf);
             PDFAParser parser = Foundries.defaultInstance().createParser(input, pdfaFlavour)) {
            PDFAValidator validator = Foundries.defaultInstance().createValidator(pdfaFlavour, false);
            return validator.validate(parser);
        }
    }

    private static boolean autoDetectedValidationIsCompliant(Path pdf)
        throws IOException, ValidationException, ModelParsingException, EncryptedPdfException {
        try (InputStream input = Files.newInputStream(pdf);
             PDFAParser parser = Foundries.defaultInstance().createParser(input)) {
            PDFAValidator validator = Foundries.defaultInstance().createValidator(
                parser.getFlavour(), false);
            return validator.validate(parser).isCompliant();
        }
    }
}

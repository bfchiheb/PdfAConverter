package tn.technes.pdfaconverter.conformance;

import org.verapdf.core.EncryptedPdfException;
import org.verapdf.core.ModelParsingException;
import org.verapdf.core.ValidationException;
import org.verapdf.gf.foundry.VeraGreenfieldFoundryProvider;
import org.verapdf.pdfa.Foundries;
import org.verapdf.pdfa.PDFAParser;
import org.verapdf.pdfa.PDFAValidator;
import org.verapdf.pdfa.flavours.PDFAFlavour;
import org.verapdf.pdfa.results.ValidationResult;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentNameDictionary;
import org.apache.pdfbox.pdmodel.PDEmbeddedFilesNameTreeNode;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.common.filespecification.PDComplexFileSpecification;
import org.apache.pdfbox.pdmodel.common.filespecification.PDEmbeddedFile;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationText;
import org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm;
import org.apache.pdfbox.pdmodel.interactive.form.PDTextField;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tn.technes.pdfaconverter.BlobConversionResult;
import tn.technes.pdfaconverter.ConversionResult;
import tn.technes.pdfaconverter.PdfAConverter;
import tn.technes.pdfaconverter.PdfAException;
import tn.technes.pdfaconverter.PdfALevel;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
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

    @Test
    void validatesUnicodeMetadata(@TempDir Path tempDir) throws Exception {
        Path output = tempDir.resolve("unicode-2b.pdf");
        try (PdfAConverter converter = PdfAConverter.builder()
            .level(PdfALevel.PDFA_2B)
            .title("日本語 PDF/A – Résumé")
            .author("Åsa Öberg")
            .subject("Архив")
            .creator("Тест")
            .build()) {
            converter.convert(devExampleFixture, output);
        }
        assertConformant(output, "2b");
    }

    @Test
    void validatesCustomGrayAndCmykProfiles(@TempDir Path tempDir) throws Exception {
        String[][] profiles = {
            {"/usr/share/color/icc/ghostscript/sgray.icc", "gray"},
            {"/usr/share/color/icc/ghostscript/default_cmyk.icc", "cmyk"}
        };
        for (String[] item : profiles) {
            Path profile = Path.of(item[0]);
            assertTrue(Files.isRegularFile(profile),
                "Required ICC profile not installed (install icc-profiles-free): " + profile);
            Path output = tempDir.resolve("profile-" + item[1] + "-2b.pdf");
            try (PdfAConverter converter = PdfAConverter.builder()
                .level(PdfALevel.PDFA_2B)
                .colorProfile(profile.toString())
                .build()) {
                converter.convert(devExampleFixture, output);
            }
            assertConformant(output, "2b");
        }
    }

    @Test
    void validatesAnnotationsFormsAndAttachmentFixtures(@TempDir Path tempDir) throws Exception {
        Path annotated = tempDir.resolve("annotated.pdf");
        createFeaturesPdf(annotated);

        Path output = tempDir.resolve("annotated-3b.pdf");
        try (PdfAConverter converter = PdfAConverter.builder()
            .level(PdfALevel.PDFA_3B)
            .embedFonts(true)
            .build()) {
            converter.convert(annotated, output);
        }
        assertConformant(output, "3b");
    }

    @Test
    void invalidPdfsProduceErrors(@TempDir Path tempDir) throws Exception {
        Path invalid = tempDir.resolve("invalid.pdf");
        Files.write(invalid, "not a PDF".getBytes(StandardCharsets.US_ASCII));
        Path output = tempDir.resolve("out.pdf");
        try (PdfAConverter converter = PdfAConverter.builder().build()) {
            assertThrows(PdfAException.class, () -> converter.convert(invalid, output));
            assertThrows(PdfAException.class, () -> converter.info(invalid));
        }
        assertFalse(Files.exists(output));
    }

    @Test
    void disabledFontEmbeddingStillConformsForStandardFontFixture(@TempDir Path tempDir)
        throws Exception {
        Path input = tempDir.resolve("standard-font.pdf");
        createUnembeddedFontPdf(input);
        Path output = tempDir.resolve("no-embed-2b.pdf");

        try (PdfAConverter converter = PdfAConverter.builder()
            .level(PdfALevel.PDFA_2B)
            .embedFonts(false)
            .build()) {
            converter.convert(input, output);
        }

        assertConformant(output, "2b");
    }

    private static void createFeaturesPdf(Path path) throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);

            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.newLineAtOffset(72, 700);
                content.showText("PDF/A conformance fixture");
                content.endText();
            }

            PDAnnotationText note = new PDAnnotationText();
            note.setRectangle(new PDRectangle(72, 600, 24, 24));
            note.setContents("Annotation content");
            page.getAnnotations().add(note);

            PDAnnotationLink link = new PDAnnotationLink();
            link.setRectangle(new PDRectangle(72, 560, 120, 20));
            PDActionURI uri = new PDActionURI();
            uri.setURI("https://example.com");
            link.setAction(uri);
            page.getAnnotations().add(link);

            PDAcroForm form = new PDAcroForm(document);
            document.getDocumentCatalog().setAcroForm(form);
            PDTextField field = new PDTextField(form);
            field.setPartialName("sampleField");
            form.getFields().add(field);
            org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget widget =
                new org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget();
            widget.setRectangle(new PDRectangle(72, 500, 180, 20));
            widget.setPage(page);
            field.setWidgets(Collections.singletonList(widget));
            page.getAnnotations().add(widget);

            PDComplexFileSpecification fileSpec = new PDComplexFileSpecification();
            fileSpec.setFile("attachment.txt");
            fileSpec.setFileUnicode("attachment.txt");
            fileSpec.getCOSObject().setItem(
                org.apache.pdfbox.cos.COSName.getPDFName("AFRelationship"),
                org.apache.pdfbox.cos.COSName.getPDFName("Data"));
            PDEmbeddedFile embedded = new PDEmbeddedFile(document,
                new ByteArrayInputStream("attached test data".getBytes(StandardCharsets.UTF_8)));
            embedded.setSubtype("text/plain");
            fileSpec.setEmbeddedFile(embedded);
            PDEmbeddedFilesNameTreeNode tree = new PDEmbeddedFilesNameTreeNode();
            HashMap<String, PDComplexFileSpecification> names = new HashMap<>();
            names.put("attachment.txt", fileSpec);
            tree.setNames(names);
            PDDocumentNameDictionary documentNames =
                new PDDocumentNameDictionary(document.getDocumentCatalog());
            documentNames.setEmbeddedFiles(tree);
            document.getDocumentCatalog().setNames(documentNames);

            document.save(path.toFile());
        }
    }

    private static void createUnembeddedFontPdf(Path path) throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDPage page = new PDPage();
            document.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                content.newLineAtOffset(72, 700);
                content.showText("Font embedding disabled");
                content.endText();
            }
            document.save(path.toFile());
        }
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

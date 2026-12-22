package tn.technes.pdfaconverter;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDMetadata;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Calendar;
import java.util.Collections;
import java.util.GregorianCalendar;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfAConverterTest {

    @Test
    void testPdfALevelMetadataMapping() {
        assertEquals("1", PdfALevel.PDFA_1B.pdfaPart());
        assertEquals("B", PdfALevel.PDFA_1B.pdfaConformance());
        assertEquals(PdfALevel.PDFA_1B, PdfALevel.fromPdfAId("1", "b"));
        assertEquals(PdfALevel.PDFA_2U, PdfALevel.fromPdfAId("2", "U"));
        assertEquals(PdfALevel.PDFA_3B, PdfALevel.fromPdfAId(" 3 ", " B "));
        assertNull(PdfALevel.fromPdfAId("9", "B"));
        assertTrue(PdfALevel.PDFA_1B.isGhostscriptSupported());
        assertTrue(PdfALevel.PDFA_2B.isGhostscriptSupported());
        assertTrue(PdfALevel.PDFA_3B.isGhostscriptSupported());
        assertFalse(PdfALevel.PDFA_2U.isGhostscriptSupported());
        assertFalse(PdfALevel.PDFA_1A.isGhostscriptSupported());
    }

    @Test
    void testBuilderChainingAndValidation() {
        PdfAConverter.Builder builder = PdfAConverter.builder()
            .level(PdfALevel.PDFA_3B)
            .embedFonts(false)
            .compress(false)
            .downsampleImages(true)
            .imageDpi(200)
            .colorProfile("/tmp/profile.icc")
            .title("Title")
            .author("Author")
            .subject("Subject")
            .creator("Creator")
            .ghostscriptPath(Path.of("/tmp/gs"))
            .timeout(Duration.ofSeconds(10))
            .maxInputBytes(1024)
            .maxOutputBytes(2048)
            .maxProcessOutputBytes(4096);
        assertNotNull(builder);

        assertThrows(NullPointerException.class, () -> PdfAConverter.builder().level(null));
        assertThrows(IllegalArgumentException.class, () -> PdfAConverter.builder().imageDpi(35));
        assertThrows(IllegalArgumentException.class, () -> PdfAConverter.builder().imageDpi(2401));
        assertThrows(NullPointerException.class, () -> PdfAConverter.builder().timeout(null));
        assertThrows(IllegalArgumentException.class, () -> PdfAConverter.builder().timeout(Duration.ZERO));
        assertThrows(IllegalArgumentException.class,
            () -> PdfAConverter.builder().timeout(Duration.ofSeconds(-1)));
        assertThrows(IllegalArgumentException.class, () -> PdfAConverter.builder().maxInputBytes(-1));
        assertThrows(IllegalArgumentException.class, () -> PdfAConverter.builder().maxOutputBytes(-1));
        assertThrows(IllegalArgumentException.class,
            () -> PdfAConverter.builder().maxProcessOutputBytes(0));
    }

    @Test
    void testResultTypes() {
        ConversionResult conversion = new ConversionResult("/tmp/out.pdf",
            Collections.singletonList("warning"));
        assertEquals("/tmp/out.pdf", conversion.outputPath());
        assertEquals(Collections.singletonList("warning"), conversion.warnings());
        assertEquals(conversion, new ConversionResult("/tmp/out.pdf",
            Collections.singletonList("warning")));
        assertEquals(conversion.hashCode(), new ConversionResult("/tmp/out.pdf",
            Collections.singletonList("warning")).hashCode());
        assertThrows(UnsupportedOperationException.class,
            () -> conversion.warnings().add("other"));

        byte[] data = {1, 2, 3};
        BlobConversionResult blob = new BlobConversionResult(data, Collections.singletonList("w"));
        data[0] = 9;
        assertArrayEquals(new byte[]{1, 2, 3}, blob.data());
        byte[] copy = blob.data();
        copy[1] = 9;
        assertArrayEquals(new byte[]{1, 2, 3}, blob.data());
        assertEquals(3, blob.size());
        assertEquals(new BlobConversionResult(new byte[]{1, 2, 3},
            Collections.singletonList("w")), blob);
        assertEquals(blob.hashCode(), new BlobConversionResult(new byte[]{1, 2, 3},
            Collections.singletonList("w")).hashCode());

        InfoResult info = new InfoResult(2, "t", "a", "s", "c", "p", "d",
            Boolean.FALSE, PdfALevel.PDFA_2B);
        assertEquals(2, info.pages());
        assertEquals(PdfALevel.PDFA_2B, info.pdfALevel());
        assertEquals(info, new InfoResult(2, "t", "a", "s", "c", "p", "d",
            Boolean.FALSE, PdfALevel.PDFA_2B));
        assertEquals(info.hashCode(), new InfoResult(2, "t", "a", "s", "c", "p", "d",
            Boolean.FALSE, PdfALevel.PDFA_2B).hashCode());
    }

    @Test
    void testVersionIsPresent() {
        String version = PdfAConverter.version();
        assertNotNull(version);
        assertFalse(version.isEmpty());
        assertTrue(version.matches("\\d+\\.\\d+\\.\\d+([.-].+)?"),
            "Unexpected version: " + version);
    }

    @Test
    void testExceptionErrorCodes() {
        assertEquals(PdfAErrorCode.UNKNOWN, new PdfAException("message").errorCode());
        assertEquals(PdfAErrorCode.CONFIGURATION,
            new PdfAException(PdfAErrorCode.CONFIGURATION, "bad config").errorCode());
    }

    @Test
    void testOperationsAfterCloseThrow() {
        PdfAConverter converter = PdfAConverter.builder().build();
        converter.close();
        converter.close();

        assertThrows(IllegalStateException.class,
            () -> converter.convert(Path.of("input.pdf"), Path.of("output.pdf")));
        assertThrows(IllegalStateException.class,
            () -> converter.convert(new byte[]{1, 2, 3}));
        assertThrows(IllegalStateException.class,
            () -> converter.info(Path.of("input.pdf")));
    }

    @Test
    void testNullArgumentsAreRejected() {
        try (PdfAConverter converter = PdfAConverter.builder().build()) {
            assertThrows(NullPointerException.class, () -> converter.convert(null, Path.of("out.pdf")));
            assertThrows(NullPointerException.class, () -> converter.convert(Path.of("in.pdf"), null));
            assertThrows(NullPointerException.class, () -> converter.convert((byte[]) null));
            assertThrows(NullPointerException.class, () -> converter.info(null));
        }
    }

    @Test
    void testInputLimitsFailBeforeLaunchingGhostscript(@TempDir Path tempDir) throws IOException {
        Path input = tempDir.resolve("input.pdf");
        Files.write(input, new byte[]{1, 2, 3});
        try (PdfAConverter converter = PdfAConverter.builder().maxInputBytes(2).build()) {
            assertEquals(PdfAErrorCode.INPUT_TOO_LARGE,
                assertThrows(PdfAException.class,
                    () -> converter.convert(input, tempDir.resolve("output.pdf"))).errorCode());
            assertEquals(PdfAErrorCode.INPUT_TOO_LARGE,
                assertThrows(PdfAException.class,
                    () -> converter.convert(new byte[]{1, 2, 3})).errorCode());
            assertTrue(assertThrows(PdfAException.class,
                () -> converter.convert(input, tempDir.resolve("output.pdf")))
                .getMessage().contains("Input file exceeds"));
        }
    }

    @Test
    void testUnsupportedLevelFailsBeforeLaunchingGhostscript(@TempDir Path tempDir) throws IOException {
        Path input = tempDir.resolve("input.pdf");
        Files.write(input, new byte[]{1, 2, 3});
        try (PdfAConverter converter = PdfAConverter.builder()
            .level(PdfALevel.PDFA_2U)
            .build()) {
            PdfAException error = assertThrows(PdfAException.class,
                () -> converter.convert(input, tempDir.resolve("output.pdf")));
            assertEquals(PdfAErrorCode.CONFIGURATION, error.errorCode());
            assertTrue(error.getMessage().contains("PDF/A-1b"), error.getMessage());
            assertTrue(error.getMessage().contains("PDF/A-2b"), error.getMessage());
            assertTrue(error.getMessage().contains("PDF/A-3b"), error.getMessage());
        }
    }

    @Test
    void testInfoReadsDocumentInformation(@TempDir Path tempDir) throws IOException {
        Path input = tempDir.resolve("info.pdf");
        try (PDDocument document = new PDDocument()) {
            document.addPage(new PDPage());
            PDDocumentInformation information = new PDDocumentInformation();
            information.setTitle("Test Document");
            information.setAuthor("Alice");
            information.setSubject("Testing");
            information.setCreator("JUnit");
            information.setProducer("PdfAConverter Tests");
            Calendar date = new GregorianCalendar(2026, Calendar.JANUARY, 1);
            information.setCreationDate(date);
            document.setDocumentInformation(information);
            document.save(input.toFile());
        }

        try (PdfAConverter converter = PdfAConverter.builder().build()) {
            InfoResult info = converter.info(input);
            assertEquals(1, info.pages());
            assertEquals("Test Document", info.title());
            assertEquals("Alice", info.author());
            assertEquals("Testing", info.subject());
            assertEquals("JUnit", info.creator());
            assertEquals("PdfAConverter Tests", info.producer());
            assertNotNull(info.creationDate());
            assertEquals(Boolean.FALSE, info.isEncrypted());
            assertNull(info.pdfALevel());
        }
        InfoResult standalone = PdfAConverter.readInfo(input);
        assertEquals(1, standalone.pages());
        assertEquals("Test Document", standalone.title());
    }

    @Test
    void testInfoReadsXmpMetadataFallback(@TempDir Path tempDir) throws IOException {
        String xmp = "<x:xmpmeta xmlns:x='adobe:ns:meta/'>"
            + "<rdf:RDF xmlns:rdf='http://www.w3.org/1999/02/22-rdf-syntax-ns#'>"
            + "<rdf:Description rdf:about='' xmlns:dc='http://purl.org/dc/elements/1.1/'"
            + " xmlns:pdfaid='http://www.aiim.org/pdfa/ns/id/'>"
            + "<dc:title><rdf:Alt><rdf:li xml:lang='x-default'>XMP Title</rdf:li></rdf:Alt></dc:title>"
            + "<dc:creator><rdf:Seq><rdf:li>XMP Author</rdf:li></rdf:Seq></dc:creator>"
            + "<dc:description><rdf:Alt><rdf:li xml:lang='x-default'>XMP Subject</rdf:li></rdf:Alt></dc:description>"
            + "<pdfaid:part>2</pdfaid:part><pdfaid:conformance>B</pdfaid:conformance>"
            + "</rdf:Description></rdf:RDF></x:xmpmeta>";
        Path input = tempDir.resolve("xmp.pdf");
        try (PDDocument document = new PDDocument()) {
            document.addPage(new PDPage());
            PDMetadata metadata = new PDMetadata(document);
            metadata.importXMPMetadata(xmp.getBytes(StandardCharsets.UTF_8));
            document.getDocumentCatalog().setMetadata(metadata);
            document.save(input.toFile());
        }

        try (PdfAConverter converter = PdfAConverter.builder().build()) {
            InfoResult info = converter.info(input);
            assertEquals("XMP Title", info.title());
            assertEquals("XMP Author", info.author());
            assertEquals("XMP Subject", info.subject());
            assertEquals(PdfALevel.PDFA_2B, info.pdfALevel());
        }
    }

    @Test
    void testInfoRejectsInvalidPdf(@TempDir Path tempDir) throws IOException {
        Path input = tempDir.resolve("invalid.pdf");
        Files.write(input, "not a pdf".getBytes(StandardCharsets.UTF_8));
        try (PdfAConverter converter = PdfAConverter.builder().build()) {
            PdfAException invalid = assertThrows(PdfAException.class, () -> converter.info(input));
            assertEquals(PdfAErrorCode.INVALID_PDF, invalid.errorCode());
            PdfAException missing = assertThrows(PdfAException.class,
                () -> converter.info(tempDir.resolve("missing.pdf")));
            assertEquals(PdfAErrorCode.INPUT_NOT_FOUND, missing.errorCode());
        }
        assertEquals(PdfAErrorCode.INVALID_PDF,
            assertThrows(PdfAException.class, () -> PdfAConverter.readInfo(input)).errorCode());
    }

    @Test
    void testArgumentsAndIccPrefix() throws IOException {
        Path profile = syntheticIcc("Display P3", "RGB ");
        IccProfile icc = IccProfile.resolve(Path.of("gs"), profile.toString());
        assertEquals(IccProfile.ColorSpace.RGB, icc.colorSpace);
        assertEquals("Display P3", icc.outputConditionIdentifier);

        PdfAOptions options = new PdfAOptions(PdfALevel.PDFA_2B, false, false, true, 200,
            profile.toString(), "Résumé (final)", "Alice", "Archive", "Tests",
            null, Duration.ofSeconds(30), 0, 0, ProcessRunner.DEFAULT_MAX_CAPTURED_BYTES);
        java.util.List<String> args = GhostscriptArguments.buildConvertCommand(
            Path.of("/usr/bin/gs"), Path.of("input.pdf"), Path.of("output.pdf"),
            Path.of("prefix.ps"), options, icc);
        assertTrue(args.contains("-dEmbedAllFonts=false"));
        assertTrue(args.contains("-dCompressPages=false"));
        assertTrue(args.contains("-dDownsampleColorImages=true"));
        assertTrue(args.contains("-dColorImageResolution=200"));
        assertTrue(args.contains("-sColorConversionStrategy=RGB"));
        assertTrue(args.contains("-dPDFA=2"));
        assertTrue(args.contains("--permit-file-read=" + profile.toAbsolutePath().normalize()));
        String docInfo = args.get(args.indexOf("-c") + 1);
        assertTrue(docInfo.contains("/Title <FEFF"));
        assertTrue(docInfo.contains("/Author (Alice)"));
        assertTrue(docInfo.contains("/DOCINFO pdfmark"));

        PdfAOptions defaults = new PdfAOptions(PdfALevel.PDFA_1B, true, true, false, 150,
            null, null, null, null, null, null, Duration.ofSeconds(30),
            0, 0, ProcessRunner.DEFAULT_MAX_CAPTURED_BYTES);
        java.util.List<String> defaultArgs = GhostscriptArguments.buildConvertCommand(
            Path.of("gs"), Path.of("in.pdf"), Path.of("out.pdf"), Path.of("prefix.ps"),
            defaults, icc);
        assertTrue(defaultArgs.contains("-dEmbedAllFonts=true"));
        assertTrue(defaultArgs.contains("-dCompressPages=true"));
        assertTrue(defaultArgs.contains("-dDownsampleColorImages=false"));
        assertFalse(defaultArgs.contains("-c"));

        String prefix = GhostscriptArguments.buildPdfaPrefix(icc);
        assertTrue(prefix.contains("/N 3"));
        assertTrue(prefix.contains("(Display P3)"));
        assertFalse(prefix.contains("(sRGB)"));
    }

    @Test
    void testIccColorSpacesAndValidation(@TempDir Path tempDir) throws IOException {
        for (String[] item : new String[][]{
            {"GRAY", "Gray 1"}, {"RGB ", "RGB 3"}, {"CMYK", "CMYK 4"}
        }) {
            Path profile = syntheticIcc(item[1], item[0]);
            IccProfile icc = IccProfile.resolve(Path.of("gs"), profile.toString());
            assertEquals(item[1], icc.outputConditionIdentifier);
            assertEquals(Integer.parseInt(item[1].substring(item[1].length() - 1)),
                icc.colorSpace.components);
        }

        Path missing = tempDir.resolve("missing.icc");
        assertThrows(PdfAException.class, () -> IccProfile.resolve(Path.of("gs"), missing.toString()));
        Path invalid = tempDir.resolve("invalid.icc");
        Files.write(invalid, "not an ICC profile".getBytes(StandardCharsets.UTF_8));
        PdfAException error = assertThrows(PdfAException.class,
            () -> IccProfile.resolve(Path.of("gs"), invalid.toString()));
        assertTrue(error.getMessage().contains("Invalid ICC color profile"), error.getMessage());
    }

    @Test
    void testOutputTransactionPublishesAtomicallyAndPreservesOnAbort(@TempDir Path tempDir)
        throws IOException {
        Path input = tempDir.resolve("input.pdf");
        Files.write(input, new byte[]{1, 2, 3});
        Path output = tempDir.resolve("output.pdf");
        Files.write(output, "previous".getBytes(StandardCharsets.UTF_8));

        try (OutputTransaction aborted = OutputTransaction.open(input, output)) {
            Files.write(aborted.stagedPath(), "partial".getBytes(StandardCharsets.UTF_8));
        }
        assertEquals("previous", new String(Files.readAllBytes(output), StandardCharsets.UTF_8));

        try (OutputTransaction committed = OutputTransaction.open(input, output)) {
            Files.write(committed.stagedPath(), "new output".getBytes(StandardCharsets.UTF_8));
            committed.publish();
        }
        assertEquals("new output", new String(Files.readAllBytes(output), StandardCharsets.UTF_8));
        try (java.util.stream.Stream<Path> entries = Files.list(tempDir)) {
            assertEquals(2, entries.count());
        }

        PdfAException samePath = assertThrows(PdfAException.class,
            () -> OutputTransaction.open(input, tempDir.resolve(".").resolve("input.pdf")));
        assertTrue(samePath.getMessage().contains("must be different"), samePath.getMessage());
        assertThrows(PdfAException.class,
            () -> OutputTransaction.open(input, tempDir.resolve("missing").resolve("out.pdf")));
        assertThrows(PdfAException.class, () -> OutputTransaction.open(input, tempDir));
    }

    @Test
    void testBareRelativeOutputPathInChildJvm(@TempDir Path tempDir) throws Exception {
        Files.write(tempDir.resolve("input.pdf"), new byte[]{1, 2, 3});
        String executable = System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT)
            .contains("win") ? "java.exe" : "java";
        Process process = new ProcessBuilder(
            Path.of(System.getProperty("java.home"), "bin", executable).toString(),
            "-cp", System.getProperty("java.class.path"),
            RelativePathProbe.class.getName(),
            "input.pdf", "output.pdf")
            .directory(tempDir.toFile())
            .redirectErrorStream(true)
            .start();
        byte[] processOutput = process.getInputStream().readAllBytes();
        int exit = process.waitFor();
        assertEquals(0, exit, new String(processOutput, StandardCharsets.UTF_8));
        assertTrue(Files.isRegularFile(tempDir.resolve("output.pdf")));
    }

    @Test
    void testGhostscriptLocatorExplicitPath(@TempDir Path tempDir) throws IOException {
        Path fakeGs = tempDir.resolve("gs");
        Files.write(fakeGs, new byte[]{1});
        assertEquals(fakeGs, new GhostscriptLocator(fakeGs).resolve());
        PdfAException error = assertThrows(PdfAException.class,
            () -> new GhostscriptLocator(tempDir.resolve("missing")).resolve());
        assertTrue(error.getMessage().contains("Configured Ghostscript executable not found"));
    }

    private static Path syntheticIcc(String description, String colorSpace) throws IOException {
        Path profile = Files.createTempFile("pdfa-profile-", ".icc");
        profile.toFile().deleteOnExit();
        byte[] descriptionBytes = description.getBytes(StandardCharsets.US_ASCII);
        int tagOffset = 132 + 12;
        int tagLength = 12 + descriptionBytes.length + 1;
        int total = tagOffset + tagLength;
        byte[] bytes = new byte[total];
        bytes[0] = (byte) (total >>> 24);
        bytes[1] = (byte) (total >>> 16);
        bytes[2] = (byte) (total >>> 8);
        bytes[3] = (byte) total;
        System.arraycopy(colorSpace.getBytes(StandardCharsets.US_ASCII), 0, bytes, 16, 4);
        bytes[36] = 'a';
        bytes[37] = 'c';
        bytes[38] = 's';
        bytes[39] = 'p';
        bytes[131] = 1;
        bytes[132] = 'd';
        bytes[133] = 'e';
        bytes[134] = 's';
        bytes[135] = 'c';
        bytes[136] = (byte) (tagOffset >>> 24);
        bytes[137] = (byte) (tagOffset >>> 16);
        bytes[138] = (byte) (tagOffset >>> 8);
        bytes[139] = (byte) tagOffset;
        bytes[140] = (byte) (tagLength >>> 24);
        bytes[141] = (byte) (tagLength >>> 16);
        bytes[142] = (byte) (tagLength >>> 8);
        bytes[143] = (byte) tagLength;
        bytes[tagOffset] = 'd';
        bytes[tagOffset + 1] = 'e';
        bytes[tagOffset + 2] = 's';
        bytes[tagOffset + 3] = 'c';
        bytes[tagOffset + 8] = (byte) (descriptionBytes.length >>> 24);
        bytes[tagOffset + 9] = (byte) (descriptionBytes.length >>> 16);
        bytes[tagOffset + 10] = (byte) (descriptionBytes.length >>> 8);
        bytes[tagOffset + 11] = (byte) descriptionBytes.length;
        System.arraycopy(descriptionBytes, 0, bytes, tagOffset + 12, descriptionBytes.length);
        Files.write(profile, bytes);
        return profile;
    }
}

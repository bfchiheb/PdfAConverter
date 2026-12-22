package tn.technes.pdfaconverter;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import static org.junit.jupiter.api.Assertions.*;

class PdfAConverterIntegrationTest {

    private static Path OUTPUT_DIR;

    @BeforeAll
    static void setup() throws IOException {
        OUTPUT_DIR = Path.of("target/pdfa-output").toAbsolutePath().normalize();
        Files.createDirectories(OUTPUT_DIR);
        System.out.println("Output directory: " + OUTPUT_DIR);
    }

    private static Path copyResource(String name, Path destination) throws IOException {
        try (InputStream input = PdfAConverterIntegrationTest.class.getResourceAsStream("/" + name)) {
            assertNotNull(input, name + " not found on classpath");
            Files.copy(input, destination, StandardCopyOption.REPLACE_EXISTING);
        }
        return destination;
    }

    private static Path inputFixture(String name) throws IOException {
        return copyResource(name, OUTPUT_DIR.resolve(name));
    }

    private static Path findGhostscript() {
        String override = System.getenv("GS_PATH");
        if (override != null && !override.isEmpty()) {
            Path path = Path.of(override);
            if (Files.isRegularFile(path)) {
                return path;
            }
        }

        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) {
            return null;
        }
        for (String dir : pathEnv.split(File.pathSeparator)) {
            if (dir.isEmpty()) {
                continue;
            }
            for (String name : new String[]{"gs", "gswin64c", "gswin64c.exe", "gswin32c.exe"}) {
                Path candidate = Path.of(dir).resolve(name);
                if (Files.isRegularFile(candidate)) {
                    return candidate;
                }
            }
        }
        return null;
    }

    @Test
    void convertDevExamplePdf() throws Exception {
        Path input = inputFixture("dev-example.pdf");

        for (PdfALevel level : new PdfALevel[]{PdfALevel.PDFA_2B, PdfALevel.PDFA_3B}) {
            Path output = OUTPUT_DIR.resolve("dev-example-" + level.name().toLowerCase() + ".pdf");

            try (PdfAConverter converter = PdfAConverter.builder()
                .level(level)
                .embedFonts(true)
                .compress(true)
                .build()) {

                ConversionResult result = converter.convert(input, output);
                assertNotNull(result.outputPath());
                assertNotNull(result.warnings());
                assertTrue(Files.exists(output), "Output not created for " + level);

                long outputSize = Files.size(output);
                assertTrue(outputSize > 1000, "Output suspiciously small for " + level);
                System.out.println("  " + level + " -> " + output + " (" + outputSize + " bytes)");

                InfoResult info = converter.info(output);
                assertEquals(6, info.pages());
                assertEquals(level, info.pdfALevel());
            }
        }
    }

    @Test
    void convertComplexPdf() throws Exception {
        Path input = inputFixture("complex-test.pdf");

        for (PdfALevel level : new PdfALevel[]{PdfALevel.PDFA_2B, PdfALevel.PDFA_3B}) {
            Path output = OUTPUT_DIR.resolve("complex-" + level.name().toLowerCase() + ".pdf");

            try (PdfAConverter converter = PdfAConverter.builder()
                .level(level)
                .embedFonts(true)
                .compress(true)
                .build()) {

                ConversionResult result = converter.convert(input, output);
                assertNotNull(result.outputPath());
                assertTrue(Files.exists(output), "Output not created for " + level);
                assertTrue(Files.size(output) > 1000, "Output suspiciously small for " + level);

                InfoResult info = converter.info(output);
                assertEquals(5, info.pages());
                assertEquals(level, info.pdfALevel());
            }
        }
    }

    @Test
    void convertPdfWithMetadata() throws Exception {
        Path input = inputFixture("dev-example.pdf");
        Path output = OUTPUT_DIR.resolve("dev-example-meta.pdf");

        try (PdfAConverter converter = PdfAConverter.builder()
            .level(PdfALevel.PDFA_3B)
            .title("Test Document")
            .author("Integration Test")
            .subject("PDF/A Conversion Test")
            .creator("PdfAConverter Integration Tests")
            .build()) {

            ConversionResult result = converter.convert(input, output);
            assertNotNull(result.outputPath());

            InfoResult info = converter.info(output);
            assertEquals("Test Document", info.title());
            assertEquals("Integration Test", info.author());
            assertEquals("PDF/A Conversion Test", info.subject());
            assertEquals("PdfAConverter Integration Tests", info.creator());
            assertEquals(PdfALevel.PDFA_3B, info.pdfALevel());
        }
    }

    @Test
    void convertWithExplicitGhostscriptPath() throws Exception {
        Path ghostscript = findGhostscript();
        Assumptions.assumeTrue(ghostscript != null, "Ghostscript executable not found on PATH");

        Path input = inputFixture("dev-example.pdf");
        Path output = OUTPUT_DIR.resolve("explicit-ghostscript-path.pdf");

        try (PdfAConverter converter = PdfAConverter.builder()
            .level(PdfALevel.PDFA_2B)
            .ghostscriptPath(ghostscript)
            .build()) {

            ConversionResult result = converter.convert(input, output);
            assertNotNull(result.outputPath());
            assertTrue(Files.exists(output));
            assertEquals(6, converter.info(output).pages());
        }
    }

    @Test
    void convertFailsWithInvalidGhostscriptPath(@TempDir Path tempDir) throws Exception {
        Path input = inputFixture("complex-test.pdf");
        Path output = OUTPUT_DIR.resolve("invalid-ghostscript-output.pdf");
        Path missing = tempDir.resolve("missing-ghostscript-executable");

        try (PdfAConverter converter = PdfAConverter.builder()
            .level(PdfALevel.PDFA_2B)
            .ghostscriptPath(missing)
            .build()) {

            PdfAException error = assertThrows(
                PdfAException.class, () -> converter.convert(input, output));
            assertNotNull(error.getMessage());
            assertTrue(error.getMessage().toLowerCase().contains("ghostscript"),
                "Expected a Ghostscript error, got: " + error.getMessage());
        }
    }

    @Test
    void convertRejectsNonExistentInput(@TempDir Path tempDir) {
        Path input = tempDir.resolve("nonexistent.pdf");
        Path output = tempDir.resolve("out.pdf");

        try (PdfAConverter converter = PdfAConverter.builder()
            .level(PdfALevel.PDFA_2B)
            .build()) {

            PdfAException error = assertThrows(
                PdfAException.class, () -> converter.convert(input, output));
            assertNotNull(error.getMessage());
        }
    }

    @Test
    void convertRejectsUnsupportedConformanceLevel(@TempDir Path tempDir) throws Exception {
        Path input = inputFixture("dev-example.pdf");
        Path output = tempDir.resolve("unsupported-level-output.pdf");

        try (PdfAConverter converter = PdfAConverter.builder()
            .level(PdfALevel.PDFA_2U)
            .build()) {

            PdfAException error = assertThrows(
                PdfAException.class, () -> converter.convert(input, output));
            assertNotNull(error.getMessage());
            assertTrue(error.getMessage().contains("PDF/A-1b"),
                "Expected supported-level guidance, got: " + error.getMessage());
        }
    }

    @Test
    void reuseConverterAcrossConversionsAndFailures(@TempDir Path tempDir) throws Exception {
        Path input = inputFixture("dev-example.pdf");
        Path output = OUTPUT_DIR.resolve("reuse-output.pdf");
        Path missing = tempDir.resolve("does-not-exist.pdf");
        Files.deleteIfExists(output);

        try (PdfAConverter converter = PdfAConverter.builder()
            .level(PdfALevel.PDFA_2B)
            .build()) {

            ConversionResult first = converter.convert(input, output);
            assertNotNull(first.outputPath());
            assertTrue(Files.size(output) > 0);

            assertThrows(PdfAException.class, () -> converter.convert(missing, output));

            ConversionResult second = converter.convert(input, output);
            assertNotNull(second.outputPath());
            assertTrue(Files.size(output) > 0);
            assertEquals(6, converter.info(output).pages());
        }
    }

    @Test
    void convertPdfBytesWithoutCallerManagedFiles() throws Exception {
        Path input = inputFixture("dev-example.pdf");
        byte[] sourceBytes = Files.readAllBytes(input);

        try (PdfAConverter converter = PdfAConverter.builder()
            .level(PdfALevel.PDFA_3B)
            .title("Blob Document")
            .author("Integration Test")
            .build()) {

            assertThrows(
                PdfAException.class,
                () -> converter.convert("not a pdf".getBytes(StandardCharsets.UTF_8)));

            BlobConversionResult result = converter.convert(sourceBytes);
            assertNotNull(result.warnings());
            assertTrue(result.size() > 1000, "Converted PDF is suspiciously small");

            byte[] converted = result.data();
            assertEquals(result.size(), converted.length);
            assertEquals('%', converted[0]);
            assertEquals('P', converted[1]);
            assertEquals('D', converted[2]);
            assertEquals('F', converted[3]);

            Path output = OUTPUT_DIR.resolve("dev-example-blob.pdf");
            Files.write(output, converted);
            assertTrue(Files.size(output) > 1000);

            InfoResult info = converter.info(output);
            assertEquals(6, info.pages());
            assertEquals("Blob Document", info.title());
            assertEquals("Integration Test", info.author());
            assertEquals(PdfALevel.PDFA_3B, info.pdfALevel());
        }
    }

    @Test
    void infoReadsSourceMetadata() throws Exception {
        Path input = inputFixture("dev-example.pdf");

        try (PdfAConverter converter = PdfAConverter.builder().build()) {
            InfoResult info = converter.info(input);

            assertEquals(6, info.pages());
            assertNotNull(info.title());
            assertFalse(info.title().isEmpty());
            assertNotNull(info.author());
            assertEquals(Boolean.FALSE, info.isEncrypted());
            assertNull(info.pdfALevel());
        }
    }

    @Test
    void verifyVersion() {
        String version = PdfAConverter.version();
        assertNotNull(version);
        assertFalse(version.isEmpty());
        assertTrue(version.matches("\\d+\\.\\d+\\.\\d+([.-].+)?"),
            "Version should be semver, got: " + version);
    }
}

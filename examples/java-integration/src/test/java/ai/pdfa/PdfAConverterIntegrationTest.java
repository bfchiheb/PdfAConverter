package ai.pdfa;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeAll;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class PdfAConverterIntegrationTest {

    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build();

    private static Path OUTPUT_DIR;

    @BeforeAll
    static void setup() throws IOException {
        OUTPUT_DIR = Path.of("target/pdfa-output").toAbsolutePath().normalize();
        Files.createDirectories(OUTPUT_DIR);
        System.out.println("Output directory: " + OUTPUT_DIR);
    }

    private static Path downloadPdf(String url, String name) throws Exception {
        Path file = OUTPUT_DIR.resolve(name);
        if (Files.exists(file)) {
            return file;
        }
        System.out.println("Downloading " + url + " ...");
        HttpRequest req = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .timeout(Duration.ofSeconds(30))
            .GET()
            .build();
        HttpResponse<InputStream> res = HTTP.send(req, HttpResponse.BodyHandlers.ofInputStream());
        assertEquals(200, res.statusCode(), "Failed to download " + url);
        Files.copy(res.body(), file);
        assertTrue(Files.size(file) > 0, "Downloaded file is empty: " + url);
        System.out.println("  -> " + file + " (" + Files.size(file) + " bytes)");
        return file;
    }

    @Test
    void convertW3cDummyPdf() throws Exception {
        Path input = downloadPdf(
            "https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf",
            "dummy.pdf"
        );

        Path output = OUTPUT_DIR.resolve("dummy-pdfa2b.pdf");

        try (PdfAConverter converter = PdfAConverter.builder()
            .level(PdfALevel.PDFA_2B)
            .validate(true)
            .build()) {

            ConversionResult result = converter.convert(input, output);
            assertTrue(result.success(), "Conversion failed: " + result.errorMessage());
            assertTrue(Files.exists(output), "Output file not created");
            assertTrue(Files.size(output) > 0, "Output file is empty");

            System.out.println("Converted -> " + output + " (" + Files.size(output) + " bytes)");

            // Validate the output
            ValidationResult validation = converter.validate(output);
            assertTrue(validation.valid() || validation.errorMessage() == null,
                "Validation error: " + validation.errorMessage());

            // Check info
            InfoResult info = converter.info(output);
            assertTrue(info.pages() == -1 || info.pages() >= 1,
                "Unexpected page count: " + info.pages());
        }
    }

    @Test
    void convertW3cDummyPdfToMultipleLevels() throws Exception {
        Path input = downloadPdf(
            "https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf",
            "dummy.pdf"
        );

        for (PdfALevel level : new PdfALevel[]{
            PdfALevel.PDFA_2B, PdfALevel.PDFA_2U, PdfALevel.PDFA_3B, PdfALevel.PDFA_3U
        }) {
            String levelName = level.name().toLowerCase();
            Path output = OUTPUT_DIR.resolve("dummy-" + levelName + ".pdf");

            try (PdfAConverter converter = PdfAConverter.builder()
                .level(level)
                .validate(true)
                .build()) {

                ConversionResult result = converter.convert(input, output);
                assertTrue(result.success(),
                    "Conversion to " + level + " failed: " + result.errorMessage());
                assertTrue(Files.exists(output), "Output not created for " + level);
                assertTrue(Files.size(output) > 0, "Output empty for " + level);

                System.out.println("Converted -> " + output + " (" + Files.size(output) + " bytes)");
            }
        }
    }

    @Test
    void convertPdfWithMetadata() throws Exception {
        Path input = downloadPdf(
            "https://www.w3.org/WAI/ER/tests/xhtml/testfiles/resources/pdf/dummy.pdf",
            "dummy.pdf"
        );

        Path output = OUTPUT_DIR.resolve("dummy-meta.pdf");

        try (PdfAConverter converter = PdfAConverter.builder()
            .level(PdfALevel.PDFA_3B)
            .title("Test Document")
            .author("Integration Test")
            .subject("PDF/A Conversion Test")
            .creator("PdfAConverter Integration Tests")
            .validate(true)
            .build()) {

            ConversionResult result = converter.convert(input, output);
            assertTrue(result.success(), "Conversion with metadata failed: " + result.errorMessage());
            System.out.println("Converted -> " + output + " (" + Files.size(output) + " bytes)");
        }
    }

    @Test
    void convertComplexPdf() throws Exception {
        URL resource = getClass().getResource("/complex-test.pdf");
        assertNotNull(resource, "complex-test.pdf not found on classpath");
        Path input = OUTPUT_DIR.resolve("complex-test.pdf");
        Files.copy(resource.openStream(), input, StandardCopyOption.REPLACE_EXISTING);
        long inputSize = Files.size(input);
        System.out.println("Complex PDF input: " + input + " (" + inputSize + " bytes, 5 pages)");

        for (PdfALevel level : new PdfALevel[]{
            PdfALevel.PDFA_2B, PdfALevel.PDFA_3B
        }) {
            String levelName = level.name().toLowerCase();
            Path output = OUTPUT_DIR.resolve("complex-" + levelName + ".pdf");

            try (PdfAConverter converter = PdfAConverter.builder()
                .level(level)
                .validate(true)
                .embedFonts(true)
                .compress(true)
                .build()) {

                ConversionResult result = converter.convert(input, output);
                assertTrue(result.success(),
                    "Complex PDF conversion to " + level + " failed: " + result.errorMessage());
                assertTrue(Files.exists(output), "Output not created for " + level);

                long outputSize = Files.size(output);
                System.out.println("Converted -> " + output + " (" + outputSize + " bytes)");

                // Verify the output is reasonable: should not be empty
                assertTrue(outputSize > 1000, "Output suspiciously small for " + level);

                // Check info
                InfoResult info = converter.info(output);
                System.out.println("  Pages: " + info.pages()
                    + ", Title: " + info.title()
                    + ", Author: " + info.author());

                // The complex PDF has 5 pages; GS NODISPLAY may return -1
                assertTrue(info.pages() == -1 || info.pages() == 5,
                    "Expected 5 pages or unknown (-1), got: " + info.pages());
            }
        }
    }

    @Test
    void convertDevExamplePdf() throws Exception {
        URL resource = getClass().getResource("/dev-example.pdf");
        assertNotNull(resource, "dev-example.pdf not found on classpath");
        Path input = OUTPUT_DIR.resolve("dev-example.pdf");
        Files.copy(resource.openStream(), input, StandardCopyOption.REPLACE_EXISTING);
        long inputSize = Files.size(input);
        System.out.println("Dev example PDF input: " + input + " (" + inputSize + " bytes)");

        for (PdfALevel level : new PdfALevel[]{
            PdfALevel.PDFA_2B, PdfALevel.PDFA_2U, PdfALevel.PDFA_3B, PdfALevel.PDFA_3U
        }) {
            String levelName = level.name().toLowerCase();
            Path output = OUTPUT_DIR.resolve("dev-example-" + levelName + ".pdf");

            try (PdfAConverter converter = PdfAConverter.builder()
                .level(level)
                .validate(true)
                .embedFonts(true)
                .compress(true)
                .build()) {

                ConversionResult result = converter.convert(input, output);
                assertTrue(result.success(),
                    "Dev example conversion to " + level + " failed: " + result.errorMessage());
                assertTrue(Files.exists(output), "Output not created for " + level);

                long outputSize = Files.size(output);
                System.out.println("  " + level + " -> " + output + " (" + outputSize + " bytes)");

                assertTrue(outputSize > 1000, "Output suspiciously small for " + level);

                // Validate output
                ValidationResult validation = converter.validate(output);
                System.out.println("    valid: " + validation.valid());
                assertTrue(validation.valid() || validation.errorMessage() == null,
                    "Validation error: " + validation.errorMessage());

                // Check info
                InfoResult info = converter.info(output);
                System.out.println("    pages: " + info.pages()
                    + ", title: " + info.title()
                    + ", author: " + info.author());
            }
        }
    }

    @Test
    void convertRejectsNonExistentInput() {
        Path input = OUTPUT_DIR.resolve("nonexistent.pdf");
        Path output = OUTPUT_DIR.resolve("out.pdf");

        try (PdfAConverter converter = PdfAConverter.builder()
            .level(PdfALevel.PDFA_2B)
            .build()) {

            ConversionResult result = converter.convert(input, output);
            assertFalse(result.success(), "Should fail on non-existent input");
            assertNotNull(result.errorMessage(), "Should have error message");
        }
    }

    @Test
    void verifyVersion() {
        String version = PdfAConverter.version();
        assertNotNull(version);
        assertFalse(version.isEmpty());
        assertTrue(version.matches("\\d+\\.\\d+\\.\\d+"),
            "Version should be semver, got: " + version);
    }

    @Test
    void reuseConverterAcrossConversionsAndFailures() throws Exception {
        URL resource = getClass().getResource("/dev-example.pdf");
        assertNotNull(resource, "dev-example.pdf not found on classpath");
        Path input = OUTPUT_DIR.resolve("reuse-dev-example.pdf");
        Files.copy(resource.openStream(), input, StandardCopyOption.REPLACE_EXISTING);

        Path output = OUTPUT_DIR.resolve("reuse-output.pdf");
        Files.deleteIfExists(output);

        try (PdfAConverter converter = PdfAConverter.builder()
            .level(PdfALevel.PDFA_2B)
            .build()) {

            ConversionResult first = converter.convert(input, output);
            assertTrue(first.success(), "First conversion failed: " + first.errorMessage());
            assertTrue(Files.size(output) > 0);

            ConversionResult failed = converter.convert(
                OUTPUT_DIR.resolve("does-not-exist.pdf"), output);
            assertFalse(failed.success(), "Missing input should fail");
            assertNotNull(failed.errorMessage(), "Failed conversion should include an error");

            ConversionResult second = converter.convert(input, output);
            assertTrue(second.success(), "Converter should remain usable after a failure: "
                + second.errorMessage());
            assertTrue(Files.size(output) > 0);

            InfoResult info = converter.info(output);
            assertTrue(info.pages() == -1 || info.pages() >= 1,
                "Unexpected page count: " + info.pages());
        }
    }
}

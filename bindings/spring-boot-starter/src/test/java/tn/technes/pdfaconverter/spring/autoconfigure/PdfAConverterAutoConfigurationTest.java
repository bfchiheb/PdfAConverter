package tn.technes.pdfaconverter.spring.autoconfigure;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.SystemEnvironmentPropertySource;
import tn.technes.pdfaconverter.ConversionResult;
import tn.technes.pdfaconverter.InfoResult;
import tn.technes.pdfaconverter.PdfAConverter;
import tn.technes.pdfaconverter.PdfAException;
import tn.technes.pdfaconverter.PdfALevel;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfAConverterAutoConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(PdfAConverterAutoConfiguration.class));

    @Test
    void autoConfiguresConverterWithDefaults() {
        contextRunner.run(context -> {
            assertEquals(1, context.getBeansOfType(PdfAConverter.class).size());

            PdfAProperties properties = context.getBean(PdfAProperties.class);
            assertEquals(PdfALevel.PDFA_2B, properties.getLevel());
            assertTrue(properties.isEmbedFonts());
            assertTrue(properties.isCompress());
            assertFalse(properties.isDownsampleImages());
            assertEquals(PdfAConverter.DEFAULT_IMAGE_DPI, properties.getImageDpi());
            assertNull(properties.getColorProfile());
            assertNull(properties.getTitle());
            assertNull(properties.getAuthor());
            assertNull(properties.getSubject());
            assertNull(properties.getCreator());
            assertNull(properties.getGhostscriptPath());

            PdfAConverter converter = context.getBean(PdfAConverter.class);
            PdfAException error = assertThrows(
                PdfAException.class, () -> converter.info(Path.of("missing-input.pdf")));
            assertNotNull(error.getMessage());
        });
    }

    @Test
    void bindsAllProperties(@TempDir Path tempDir) throws IOException {
        String ghostscriptPath = tempDir.resolve("missing-gs").toAbsolutePath().toString();
        Path input = tempDir.resolve("input.pdf");
        Path output = tempDir.resolve("output.pdf");
        writeMinimalPdf(input);

        contextRunner.withPropertyValues(
            "pdfaconverter.level=3b",
            "pdfaconverter.embed-fonts=false",
            "pdfaconverter.compress=false",
            "pdfaconverter.downsample-images=true",
            "pdfaconverter.image-dpi=200",
            "pdfaconverter.color-profile=/opt/profiles/srgb.icc",
            "pdfaconverter.title=Spring Boot Report",
            "pdfaconverter.author=Alice",
            "pdfaconverter.subject=Archive",
            "pdfaconverter.creator=Starter Test",
            "pdfaconverter.ghostscript-path=" + ghostscriptPath
        ).run(context -> {
            PdfAProperties properties = context.getBean(PdfAProperties.class);
            assertEquals(PdfALevel.PDFA_3B, properties.getLevel());
            assertFalse(properties.isEmbedFonts());
            assertFalse(properties.isCompress());
            assertTrue(properties.isDownsampleImages());
            assertEquals(200, properties.getImageDpi());
            assertEquals("/opt/profiles/srgb.icc", properties.getColorProfile());
            assertEquals("Spring Boot Report", properties.getTitle());
            assertEquals("Alice", properties.getAuthor());
            assertEquals("Archive", properties.getSubject());
            assertEquals("Starter Test", properties.getCreator());
            assertEquals(Path.of(ghostscriptPath), properties.getGhostscriptPath());

            PdfAConverter converter = context.getBean(PdfAConverter.class);
            PdfAException error = assertThrows(
                PdfAException.class, () -> converter.convert(input, output));
            assertNotNull(error.getMessage());
            assertTrue(error.getMessage().contains(ghostscriptPath),
                "Expected configured Ghostscript path in error: " + error.getMessage());
        });
    }

    @Test
    void bindsLevelAliases() {
        Map<String, PdfALevel> levels = new HashMap<>();
        levels.put("1b", PdfALevel.PDFA_1B);
        levels.put("PDFA_1B", PdfALevel.PDFA_1B);
        levels.put("PDF/A-1b", PdfALevel.PDFA_1B);
        levels.put("2B", PdfALevel.PDFA_2B);
        levels.put("pdfa_2b", PdfALevel.PDFA_2B);
        levels.put("3b", PdfALevel.PDFA_3B);
        levels.put("PDF/A-3B", PdfALevel.PDFA_3B);

        for (Map.Entry<String, PdfALevel> entry : levels.entrySet()) {
            contextRunner.withPropertyValues("pdfaconverter.level=" + entry.getKey()).run(context -> {
                assertNull(context.getStartupFailure(),
                    "Failed for level " + entry.getKey());
                assertEquals(entry.getValue(),
                    context.getBean(PdfAProperties.class).getLevel());
            });
        }
    }

    @Test
    void rejectsUnsupportedLevelAtStartup() {
        contextRunner.withPropertyValues("pdfaconverter.level=2u").run(context -> {
            Throwable failure = context.getStartupFailure();
            assertNotNull(failure, "Context should fail fast for unsupported levels");
            assertTrue(causeMessages(failure).contains("Unsupported PDF/A level '2u'"),
                "Unexpected failure: " + causeMessages(failure));
        });
    }

    @Test
    void supportsRelaxedEnvironmentVariableBinding() {
        Map<String, Object> environment = new HashMap<>();
        environment.put("PDFACONVERTER_LEVEL", "1b");
        environment.put("PDFACONVERTER_EMBED_FONTS", "false");
        environment.put("PDFACONVERTER_COMPRESS", "false");
        environment.put("PDFACONVERTER_TITLE", "Environment Title");
        environment.put("PDFACONVERTER_AUTHOR", "Environment Author");

        contextRunner.withInitializer(context -> context.getEnvironment().getPropertySources()
            .addFirst(new SystemEnvironmentPropertySource("testEnvironment", environment))
        ).run(context -> {
            assertNull(context.getStartupFailure(), "Environment binding failed: "
                + context.getStartupFailure());
            PdfAProperties properties = context.getBean(PdfAProperties.class);
            assertEquals(PdfALevel.PDFA_1B, properties.getLevel());
            assertFalse(properties.isEmbedFonts());
            assertFalse(properties.isCompress());
            assertEquals("Environment Title", properties.getTitle());
            assertEquals("Environment Author", properties.getAuthor());
        });
    }

    @Test
    void backsOffWhenApplicationDefinesConverter() {
        PdfAConverter custom = PdfAConverter.builder().build();

        contextRunner.withBean(PdfAConverter.class, () -> custom).run(context -> {
            assertEquals(1, context.getBeansOfType(PdfAConverter.class).size());
            assertSame(custom, context.getBean(PdfAConverter.class));
        });
    }

    @Test
    void closesConverterWhenContextShutsDown() {
        contextRunner.run(context -> {
            PdfAConverter converter = context.getBean(PdfAConverter.class);
            assertThrows(PdfAException.class,
                () -> converter.info(Path.of("missing-input.pdf")));

            context.close();

            assertThrows(IllegalStateException.class,
                () -> converter.info(Path.of("missing-input.pdf")));
        });
    }

    @Test
    void convertsPdfWithBoundProperties(@TempDir Path tempDir) throws IOException {
        Path ghostscript = findGhostscript();
        Assumptions.assumeTrue(ghostscript != null, "Ghostscript executable not found on PATH");

        Path input = tempDir.resolve("input.pdf");
        Path output = tempDir.resolve("output.pdf");
        writeMinimalPdf(input);

        contextRunner.withPropertyValues(
            "pdfaconverter.level=2b",
            "pdfaconverter.embed-fonts=true",
            "pdfaconverter.compress=false",
            "pdfaconverter.title=Spring Boot Document",
            "pdfaconverter.author=Starter Test",
            "pdfaconverter.subject=Properties",
            "pdfaconverter.creator=Spring Context",
            "pdfaconverter.ghostscript-path=" + ghostscript.toAbsolutePath()
        ).run(context -> {
            PdfAConverter converter = context.getBean(PdfAConverter.class);
            ConversionResult result = converter.convert(input, output);
            assertEquals(output.toString(), result.outputPath());
            assertTrue(Files.size(output) > 100);

            InfoResult info = converter.info(output);
            assertEquals(1, info.pages());
            assertEquals("Spring Boot Document", info.title());
            assertEquals("Starter Test", info.author());
            assertEquals("Properties", info.subject());
            assertEquals("Spring Context", info.creator());
            assertEquals(PdfALevel.PDFA_2B, info.pdfALevel());
        });
    }

    private static String causeMessages(Throwable failure) {
        StringBuilder messages = new StringBuilder();
        Throwable current = failure;
        while (current != null) {
            if (current.getMessage() != null) {
                messages.append(current.getMessage()).append('\n');
            }
            current = current.getCause();
        }
        return messages.toString();
    }

    private static void writeMinimalPdf(Path path) throws IOException {
        String[] objects = {
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
            "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] >>"
        };
        StringBuilder pdf = new StringBuilder("%PDF-1.4\n");
        int[] offsets = new int[objects.length];
        for (int i = 0; i < objects.length; i++) {
            offsets[i] = pdf.length();
            pdf.append(i + 1).append(" 0 obj\n").append(objects[i]).append("\nendobj\n");
        }
        int xrefOffset = pdf.length();
        pdf.append("xref\n0 ").append(objects.length + 1).append('\n');
        pdf.append("0000000000 65535 f \n");
        for (int offset : offsets) {
            pdf.append(String.format("%010d 00000 n \n", offset));
        }
        pdf.append("trailer\n<< /Size ").append(objects.length + 1)
            .append(" /Root 1 0 R >>\nstartxref\n").append(xrefOffset).append("\n%%EOF\n");
        Files.write(path, pdf.toString().getBytes(StandardCharsets.US_ASCII));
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
            for (String name : new String[]{"gs", "gswin64c.exe", "gswin32c.exe"}) {
                Path candidate = Path.of(dir).resolve(name);
                if (Files.isRegularFile(candidate)) {
                    return candidate;
                }
            }
        }
        return null;
    }
}

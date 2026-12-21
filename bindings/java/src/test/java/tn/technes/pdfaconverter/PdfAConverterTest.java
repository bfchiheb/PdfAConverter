package tn.technes.pdfaconverter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

class PdfAConverterTest {

    @Test
    void testPdfALevelEnumValues() {
        assertEquals(0, PdfALevel.PDFA_1B.nativeValue);
        assertEquals(1, PdfALevel.PDFA_1A.nativeValue);
        assertEquals(2, PdfALevel.PDFA_2B.nativeValue);
        assertEquals(3, PdfALevel.PDFA_2A.nativeValue);
        assertEquals(4, PdfALevel.PDFA_2U.nativeValue);
        assertEquals(5, PdfALevel.PDFA_3B.nativeValue);
        assertEquals(6, PdfALevel.PDFA_3A.nativeValue);
        assertEquals(7, PdfALevel.PDFA_3U.nativeValue);
    }

    @Test
    void testPdfALevelFromNative() {
        assertEquals(PdfALevel.PDFA_1B, PdfALevel.fromNative(0));
        assertEquals(PdfALevel.PDFA_2B, PdfALevel.fromNative(2));
        assertEquals(PdfALevel.PDFA_3U, PdfALevel.fromNative(7));
    }

    @Test
    void testPdfALevelFromNativeInvalid() {
        assertThrows(IllegalArgumentException.class, () -> PdfALevel.fromNative(99));
    }

    @Test
    void testBuilderDefaults() {
        PdfAConverter.Builder builder = PdfAConverter.builder();
        assertNotNull(builder);
    }

    @Test
    void testBuilderChaining() {
        PdfAConverter.Builder builder = PdfAConverter.builder()
            .level(PdfALevel.PDFA_3B)
            .embedFonts(false)
            .compress(false)
            .title("Test Document")
            .author("Alice")
            .subject("Testing")
            .creator("JUnit");

        assertNotNull(builder);
    }

    @Test
    void testBuilderRejectsNullLevel() {
        assertThrows(NullPointerException.class, () -> PdfAConverter.builder().level(null));
    }

    @Test
    void testVersion() {
        String version = PdfAConverter.version();
        assertNotNull(version);
        assertFalse(version.isEmpty());
    }

    @Test
    void testConverterLifecycle(@TempDir Path tempDir) {
        assertDoesNotThrow(() -> {
            PdfAConverter converter = PdfAConverter.builder()
                .level(PdfALevel.PDFA_2B)
                .build();
            assertNotNull(converter);
            converter.close();
        });
    }

    @Test
    void testCloseIsIdempotent() {
        PdfAConverter converter = PdfAConverter.builder().build();
        converter.close();
        assertDoesNotThrow(converter::close);
        assertDoesNotThrow(converter::close);
    }

    @Test
    void testOperationsAfterCloseThrow(@TempDir Path tempDir) {
        PdfAConverter converter = PdfAConverter.builder().build();
        converter.close();

        Path input = tempDir.resolve("input.pdf");
        Path output = tempDir.resolve("output.pdf");

        assertThrows(IllegalStateException.class, () -> converter.convert(input, output));
        assertThrows(IllegalStateException.class, () -> converter.info(input));
    }

    @Test
    void testNullPathArgumentsRejected(@TempDir Path tempDir) {
        try (PdfAConverter converter = PdfAConverter.builder().build()) {
            Path file = tempDir.resolve("file.pdf");

            assertThrows(NullPointerException.class, () -> converter.convert(null, file));
            assertThrows(NullPointerException.class, () -> converter.convert(file, null));
            assertThrows(NullPointerException.class, () -> converter.info(null));
        }
    }

    @Test
    void testConvertFailureThrowsPdfAException(@TempDir Path tempDir) {
        try (PdfAConverter converter = PdfAConverter.builder().build()) {
            Path missing = tempDir.resolve("missing.pdf");
            Path output = tempDir.resolve("output.pdf");

            PdfAException error = assertThrows(
                PdfAException.class, () -> converter.convert(missing, output));
            assertNotNull(error.getMessage());
            assertFalse(error.getMessage().isEmpty());

            // A failed conversion must leave the converter usable.
            assertThrows(PdfAException.class, () -> converter.convert(missing, output));
        }
    }

    @Test
    void testInfoFailureThrowsPdfAException(@TempDir Path tempDir) {
        try (PdfAConverter converter = PdfAConverter.builder().build()) {
            Path missing = tempDir.resolve("missing.pdf");

            PdfAException error = assertThrows(PdfAException.class, () -> converter.info(missing));
            assertNotNull(error.getMessage());
            assertFalse(error.getMessage().isEmpty());
        }
    }

    @Test
    void testConvertBytesRejectsNullEmptyAndInvalidInput() {
        try (PdfAConverter converter = PdfAConverter.builder().build()) {
            assertThrows(NullPointerException.class, () -> converter.convert((byte[]) null));

            PdfAException empty = assertThrows(
                PdfAException.class, () -> converter.convert(new byte[0]));
            assertNotNull(empty.getMessage());
            assertFalse(empty.getMessage().isEmpty());

            PdfAException invalid = assertThrows(
                PdfAException.class,
                () -> converter.convert("not a pdf".getBytes(StandardCharsets.UTF_8)));
            assertNotNull(invalid.getMessage());
            assertFalse(invalid.getMessage().isEmpty());
        }
    }

    @Test
    void testConvertBytesAfterCloseThrows() {
        PdfAConverter converter = PdfAConverter.builder().build();
        converter.close();

        assertThrows(IllegalStateException.class,
            () -> converter.convert("data".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void testBlobConversionResultIsImmutableAndValueBased() {
        byte[] source = {1, 2, 3};
        BlobConversionResult result =
            new BlobConversionResult(source, Collections.singletonList("warning"));

        source[0] = 9;
        assertArrayEquals(new byte[]{1, 2, 3}, result.data());
        assertEquals(3, result.size());

        byte[] copy = result.data();
        copy[1] = 9;
        assertArrayEquals(new byte[]{1, 2, 3}, result.data());

        assertEquals(
            new BlobConversionResult(new byte[]{1, 2, 3}, Collections.singletonList("warning")),
            result);
        assertEquals(result.hashCode(), new BlobConversionResult(
            new byte[]{1, 2, 3}, Collections.singletonList("warning")).hashCode());
        assertThrows(
            UnsupportedOperationException.class,
            () -> result.warnings().add("another"));
        assertTrue(result.toString().contains("size=3"));
    }

    @Test
    void testBlobResultNativeLayout() {
        assertEquals(40, new NativeLibrary.PdfABlobConversionResult().size());
    }

    @Test
    void testBuilderAcceptsGhostscriptPath(@TempDir Path tempDir) {
        Path fakeGs = tempDir.resolve("gs");

        try (PdfAConverter converter = PdfAConverter.builder()
            .ghostscriptPath(fakeGs)
            .build()) {
            assertNotNull(converter);
        }
    }

    @Test
    void testDetectsNativeAccessDenialInCauseChain() {
        Exception denied = new Exception("wrapper",
            new IllegalCallerException("Illegal native access from an unnamed module"));

        assertTrue(PdfAConverter.isNativeAccessDenied(denied));
        assertTrue(PdfAConverter.isNativeAccessDenied(
            new Exception("Restricted methods will be blocked")));
        assertFalse(PdfAConverter.isNativeAccessDenied(
            new Exception("Failed to load native library")));
    }
}

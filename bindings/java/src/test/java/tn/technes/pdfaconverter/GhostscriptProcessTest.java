package tn.technes.pdfaconverter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledOnOs({OS.LINUX, OS.MAC})
class GhostscriptProcessTest {

    @Test
    void testBackendFailurePreservesExistingOutputAndCleansStaging(@TempDir Path tempDir)
        throws IOException {
        Fixture fixture = fixture(tempDir, "#!/bin/sh\necho 'Error: simulated failure' >&2\nexit 1\n");
        Path output = tempDir.resolve("output.pdf");
        Files.write(output, "previous".getBytes(StandardCharsets.UTF_8));

        try (PdfAConverter converter = fixture.converter(Duration.ofSeconds(5))) {
            PdfAException error = assertThrows(PdfAException.class,
                () -> converter.convert(fixture.input, output));
            assertEquals(PdfAErrorCode.GHOSTSCRIPT_FAILED, error.errorCode());
            assertTrue(error.getMessage().contains("simulated failure"), error.getMessage());
        }

        assertEquals("previous", new String(Files.readAllBytes(output), StandardCharsets.UTF_8));
        assertDirectoryEntries(tempDir, "input.pdf", "output.pdf", "gs", "profile.icc");
    }

    @Test
    void testOutputLimitPreventsPublicationAndPreservesExistingOutput(@TempDir Path tempDir)
        throws IOException {
        String script = "#!/bin/sh\n"
            + "output=''\n"
            + "for arg in \"$@\"; do case \"$arg\" in -sOutputFile=*) output=\"${arg#-sOutputFile=}\";; esac; done\n"
            + "printf '0123456789' > \"$output\"\n"
            + "exit 0\n";
        Fixture fixture = fixture(tempDir, script);
        Path output = tempDir.resolve("output.pdf");
        Files.write(output, "previous".getBytes(StandardCharsets.UTF_8));

        try (PdfAConverter converter = PdfAConverter.builder()
            .ghostscriptPath(fixture.ghostscript)
            .colorProfile(fixture.profile.toString())
            .maxOutputBytes(5)
            .build()) {
            PdfAException error = assertThrows(PdfAException.class,
                () -> converter.convert(fixture.input, output));
            assertEquals(PdfAErrorCode.OUTPUT_TOO_LARGE, error.errorCode());
            assertTrue(error.getMessage().contains("Converted output exceeds"), error.getMessage());
        }

        assertEquals("previous", new String(Files.readAllBytes(output), StandardCharsets.UTF_8));
        assertDirectoryEntries(tempDir, "input.pdf", "output.pdf", "gs", "profile.icc");
    }

    @Test
    void testProcessOutputCaptureIsBounded() {
        ProcessRunner.Result result = ProcessRunner.run(
            java.util.Arrays.asList("/bin/sh", "-c", "printf '0123456789' >&2"),
            Duration.ofSeconds(5), 4);
        assertEquals(0, result.exitCode);
        assertTrue(result.stderr.startsWith("0123"), result.stderr);
        assertTrue(result.stderr.contains("output truncated"), result.stderr);
    }

    @Test
    void testHardLinkAndSymlinkAliasesAreRejected(@TempDir Path tempDir) throws IOException {
        Path input = tempDir.resolve("input.pdf");
        Files.write(input, new byte[]{1, 2, 3});
        Path hardLink = tempDir.resolve("hard-link.pdf");
        Path symlink = tempDir.resolve("symbolic-link.pdf");
        Files.createLink(hardLink, input);
        Files.createSymbolicLink(symlink, input);

        for (Path alias : java.util.Arrays.asList(hardLink, symlink)) {
            PdfAException error = assertThrows(PdfAException.class,
                () -> OutputTransaction.open(input, alias));
            assertEquals(PdfAErrorCode.CONFIGURATION, error.errorCode());
            assertTrue(error.getMessage().contains("must be different"), error.getMessage());
        }
    }

    @Test
    void testPermissionsArePreservedOnReplacement(@TempDir Path tempDir) throws IOException {
        Path input = tempDir.resolve("input.pdf");
        Path output = tempDir.resolve("output.pdf");
        Files.write(input, new byte[]{1, 2, 3});
        Files.write(output, new byte[]{4, 5, 6});
        Files.setPosixFilePermissions(output, PosixFilePermissions.fromString("rw-r-----"));

        try (OutputTransaction transaction = OutputTransaction.open(input, output)) {
            Files.write(transaction.stagedPath(), "new".getBytes(StandardCharsets.UTF_8));
            transaction.publish();
        }

        assertEquals("rw-r-----",
            PosixFilePermissions.toString(Files.getPosixFilePermissions(output)));
        assertEquals("new", new String(Files.readAllBytes(output), StandardCharsets.UTF_8));
    }

    @Test
    void testTimeoutStopsGhostscriptAndFails(@TempDir Path tempDir) throws IOException {
        Fixture fixture = fixture(tempDir, "#!/bin/sh\nsleep 10\n");

        long start = System.nanoTime();
        try (PdfAConverter converter = fixture.converter(Duration.ofMillis(300))) {
            PdfAException error = assertThrows(PdfAException.class,
                () -> converter.convert(fixture.input, tempDir.resolve("output.pdf")));
            assertEquals(PdfAErrorCode.GHOSTSCRIPT_TIMEOUT, error.errorCode());
            assertTrue(error.getMessage().contains("timed out"), error.getMessage());
        }
        long elapsedMillis = Duration.ofNanos(System.nanoTime() - start).toMillis();
        assertTrue(elapsedMillis < 5000, "timeout took too long: " + elapsedMillis + "ms");
        assertDirectoryEntries(tempDir, "input.pdf", "gs", "profile.icc");
    }

    private static Fixture fixture(Path tempDir, String script) throws IOException {
        Path input = tempDir.resolve("input.pdf");
        Files.write(input, new byte[]{1, 2, 3});
        Path profile = tempDir.resolve("profile.icc");
        Files.write(profile, rgbIcc());
        Path gs = tempDir.resolve("gs");
        Files.write(gs, script.getBytes(StandardCharsets.UTF_8));
        Files.setPosixFilePermissions(gs, PosixFilePermissions.fromString("rwxr-xr-x"));
        return new Fixture(input, profile, gs);
    }

    private static void assertDirectoryEntries(Path directory, String... expected) throws IOException {
        String[] actual;
        try (Stream<Path> entries = Files.list(directory)) {
            actual = entries.map(path -> path.getFileName().toString()).sorted().toArray(String[]::new);
        }
        String[] sortedExpected = expected.clone();
        java.util.Arrays.sort(sortedExpected);
        org.junit.jupiter.api.Assertions.assertArrayEquals(sortedExpected, actual);
    }

    private static byte[] rgbIcc() {
        byte[] bytes = new byte[132];
        bytes[0] = 0;
        bytes[1] = 0;
        bytes[2] = 0;
        bytes[3] = (byte) 132;
        System.arraycopy("RGB ".getBytes(StandardCharsets.US_ASCII), 0, bytes, 16, 4);
        System.arraycopy("acsp".getBytes(StandardCharsets.US_ASCII), 0, bytes, 36, 4);
        return bytes;
    }

    private static final class Fixture {
        final Path input;
        final Path profile;
        final Path ghostscript;

        Fixture(Path input, Path profile, Path ghostscript) {
            this.input = input;
            this.profile = profile;
            this.ghostscript = ghostscript;
        }

        PdfAConverter converter(Duration timeout) {
            return PdfAConverter.builder()
                .ghostscriptPath(ghostscript)
                .colorProfile(profile.toString())
                .timeout(timeout)
                .build();
        }
    }
}

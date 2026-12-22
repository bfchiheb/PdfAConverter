package tn.technes.pdfaconverter;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;

final class OutputTransaction implements AutoCloseable {
    private final Path output;
    private final Path staged;
    private boolean published;

    private OutputTransaction(Path output, Path staged) {
        this.output = output;
        this.staged = staged;
    }

    static OutputTransaction open(Path input, Path output) {
        Path absoluteInput = input.toAbsolutePath().normalize();
        Path absoluteOutput = output.toAbsolutePath().normalize();
        if (absoluteOutput.getFileName() == null) {
            throw new PdfAException(PdfAErrorCode.OUTPUT_NOT_WRITABLE,
                "Output path has no file name: " + output);
        }
        Path directory = absoluteOutput.getParent();
        if (directory == null || !Files.isDirectory(directory)) {
            throw new PdfAException(PdfAErrorCode.OUTPUT_NOT_WRITABLE,
                "Output directory not writable: " + directory);
        }
        if (Files.isDirectory(absoluteOutput)) {
            throw new PdfAException(PdfAErrorCode.OUTPUT_NOT_WRITABLE,
                "Output path is a directory: " + output);
        }
        if (sameFile(absoluteInput, absoluteOutput)) {
            throw new PdfAException(PdfAErrorCode.CONFIGURATION,
                "Input and output paths must be different: " + output);
        }
        try {
            Path staged = Files.createTempFile(directory, ".pdfa-output-", ".pdf");
            return new OutputTransaction(absoluteOutput, staged);
        } catch (IOException e) {
            throw new PdfAException(PdfAErrorCode.OUTPUT_NOT_WRITABLE,
                "Output directory not writable: " + directory + " (" + e.getMessage() + ")", e);
        }
    }

    private static boolean sameFile(Path input, Path output) {
        try {
            if (Files.exists(output) && Files.isSameFile(input, output)) {
                return true;
            }
            if (!Files.exists(output)) {
                Path inputReal = input.toRealPath();
                Path outputReal = output.getParent().toRealPath().resolve(output.getFileName());
                return inputReal.equals(outputReal);
            }
        } catch (IOException e) {
            throw new PdfAException(PdfAErrorCode.IO,
                "Failed to resolve input/output paths: " + e.getMessage(), e);
        }
        return false;
    }

    Path stagedPath() {
        return staged;
    }

    void publish() {
        try {
            if (!Files.isRegularFile(staged) || Files.size(staged) == 0) {
                throw new PdfAException(PdfAErrorCode.GHOSTSCRIPT_FAILED,
                    "Ghostscript reported success but the output file was not created or was empty");
            }
            preservePermissions();
            try {
                Files.move(staged, output,
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(staged, output, StandardCopyOption.REPLACE_EXISTING);
            }
            published = true;
        } catch (IOException e) {
            throw new PdfAException(PdfAErrorCode.OUTPUT_NOT_WRITABLE,
                "Failed to publish converted output " + output + ": " + e.getMessage(), e);
        }
    }

    private void preservePermissions() {
        if (!FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
            return;
        }
        try {
            Set<PosixFilePermission> permissions = Files.exists(output)
                ? Files.getPosixFilePermissions(output)
                : PosixFilePermissions.fromString("rw-r--r--");
            Files.setPosixFilePermissions(staged, permissions);
        } catch (IOException | UnsupportedOperationException ignored) {
            // Permission preservation is best-effort.
        }
    }

    @Override
    public void close() {
        if (!published) {
            try {
                Files.deleteIfExists(staged);
            } catch (IOException ignored) {
                // Best-effort cleanup of the staged output.
            }
        }
    }
}

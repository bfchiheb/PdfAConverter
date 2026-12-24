package tn.technes.pdfaconverter;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.stream.Stream;

/**
 * Configures and runs PDF/A conversion and PDF information queries.
 *
 * <p>Conversion invokes a separately installed Ghostscript executable through
 * {@link ProcessBuilder}; no shell is used. Ghostscript is located from an
 * explicit path, {@code GS_PATH}, {@code PATH}, or common installation paths.
 *
 * <p>Instances are created with {@link #builder()}. Conversion and information
 * operations may run concurrently. {@link #close()} marks the converter closed
 * and waits for active operations to finish.
 *
 * <p>{@link #convert(Path, Path)} and {@link #convert(byte[])} throw
 * {@link PdfAException} when conversion fails; {@link #info(Path)} throws
 * {@link PdfAException} when information cannot be read.
 */
public final class PdfAConverter implements AutoCloseable {
    /** Minimum accepted image downsampling resolution in DPI. */
    public static final int MIN_IMAGE_DPI = 36;
    /** Maximum accepted image downsampling resolution in DPI. */
    public static final int MAX_IMAGE_DPI = 2400;
    /** Default image downsampling resolution in DPI. */
    public static final int DEFAULT_IMAGE_DPI = 150;
    /** Default Ghostscript process timeout. */
    public static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(60);

    private static final String VERSION = loadVersion();

    private final PdfAOptions options;
    private final GhostscriptLocator ghostscriptLocator;
    private final Object lifecycleLock = new Object();
    private boolean closed;
    private int activeOperations;
    private volatile IccProfile cachedIccProfile;

    private PdfAConverter(PdfAOptions options) {
        this.options = options;
        this.ghostscriptLocator = new GhostscriptLocator(options.ghostscriptPath);
    }

    private static String loadVersion() {
        Package pkg = PdfAConverter.class.getPackage();
        if (pkg != null && pkg.getImplementationVersion() != null
            && !pkg.getImplementationVersion().trim().isEmpty()) {
            return pkg.getImplementationVersion().trim();
        }
        try (InputStream input = PdfAConverter.class.getResourceAsStream("version.properties")) {
            if (input != null) {
                Properties properties = new Properties();
                properties.load(input);
                String version = properties.getProperty("version");
                if (version != null && !version.trim().isEmpty()) {
                    return version.trim();
                }
            }
        } catch (IOException ignored) {
            // Fall through to the development fallback.
        }
        return "development";
    }

    /**
     * Returns the version of the converter library.
     *
     * @return version string
     */
    public static String version() {
        return VERSION;
    }

    /**
     * Creates a new builder for configuring a converter.
     *
     * @return a new builder with default options
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * Builder for {@link PdfAConverter} instances.
     *
     * <p>Defaults: PDF/A-2b target level, font embedding and compression
     * enabled, image downsampling disabled (150 DPI when enabled), 60-second
     * Ghostscript timeout, and no color profile, document metadata, or custom
     * Ghostscript path. Optional values accept {@code null} to leave them unset.
     */
    public static final class Builder {
        private PdfALevel level = PdfALevel.PDFA_2B;
        private boolean embedFonts = true;
        private boolean compress = true;
        private boolean downsampleImages;
        private int imageDpi = DEFAULT_IMAGE_DPI;
        private String colorProfile;
        private String title;
        private String author;
        private String subject;
        private String creator;
        private String ghostscriptPath;
        private Duration timeout = DEFAULT_TIMEOUT;
        private long maxInputBytes;
        private long maxOutputBytes;
        private int maxProcessOutputBytes = ProcessRunner.DEFAULT_MAX_CAPTURED_BYTES;

        Builder() {
        }

        /**
         * Sets the target PDF/A conformance level.
         *
         * @param level target level, default {@link PdfALevel#PDFA_2B}
         * @return this builder
         * @throws NullPointerException if {@code level} is {@code null}
         */
        public Builder level(PdfALevel level) {
            this.level = Objects.requireNonNull(level, "level");
            return this;
        }

        /**
         * Sets whether all fonts should be embedded.
         *
         * @param embedFonts {@code true} to embed fonts, default {@code true}
         * @return this builder
         */
        public Builder embedFonts(boolean embedFonts) {
            this.embedFonts = embedFonts;
            return this;
        }

        /**
         * Sets whether page content and image compression should be enabled.
         *
         * <p>This does not change image resolution.
         *
         * @param compress {@code true} to enable compression, default {@code true}
         * @return this builder
         */
        public Builder compress(boolean compress) {
            this.compress = compress;
            return this;
        }

        /**
         * Sets whether images should be downsampled.
         *
         * @param downsampleImages {@code true} to downsample images, default {@code false}
         * @return this builder
         */
        public Builder downsampleImages(boolean downsampleImages) {
            this.downsampleImages = downsampleImages;
            return this;
        }

        /**
         * Sets the image resolution used when downsampling is enabled.
         *
         * @param imageDpi resolution in DPI from {@value PdfAConverter#MIN_IMAGE_DPI}
         *     to {@value PdfAConverter#MAX_IMAGE_DPI}, default {@value PdfAConverter#DEFAULT_IMAGE_DPI}
         * @return this builder
         * @throws IllegalArgumentException if the resolution is outside the accepted range
         */
        public Builder imageDpi(int imageDpi) {
            if (imageDpi < MIN_IMAGE_DPI || imageDpi > MAX_IMAGE_DPI) {
                throw new IllegalArgumentException(
                    "imageDpi must be between " + MIN_IMAGE_DPI + " and "
                        + MAX_IMAGE_DPI + ", got " + imageDpi);
            }
            this.imageDpi = imageDpi;
            return this;
        }

        /**
         * Sets the path to an ICC color profile.
         *
         * @param colorProfile path to an ICC profile, or {@code null} for auto-detection
         * @return this builder
         */
        public Builder colorProfile(String colorProfile) {
            this.colorProfile = colorProfile;
            return this;
        }

        /**
         * Sets the document title metadata.
         *
         * @param title document title, or {@code null} to leave unset
         * @return this builder
         */
        public Builder title(String title) {
            this.title = title;
            return this;
        }

        /**
         * Sets the document author metadata.
         *
         * @param author document author, or {@code null} to leave unset
         * @return this builder
         */
        public Builder author(String author) {
            this.author = author;
            return this;
        }

        /**
         * Sets the document subject metadata.
         *
         * @param subject document subject, or {@code null} to leave unset
         * @return this builder
         */
        public Builder subject(String subject) {
            this.subject = subject;
            return this;
        }

        /**
         * Sets the document creator metadata.
         *
         * @param creator application that created the document, or {@code null} to leave unset
         * @return this builder
         */
        public Builder creator(String creator) {
            this.creator = creator;
            return this;
        }

        /**
         * Sets an explicit path to the Ghostscript executable.
         *
         * @param ghostscriptPath path to the executable, or {@code null} for auto-detection
         * @return this builder
         */
        public Builder ghostscriptPath(Path ghostscriptPath) {
            this.ghostscriptPath = ghostscriptPath == null ? null : ghostscriptPath.toString();
            return this;
        }

        /**
         * Sets the maximum time to wait for a Ghostscript conversion.
         *
         * @param timeout positive timeout, default 60 seconds
         * @return this builder
         * @throws NullPointerException if {@code timeout} is {@code null}
         * @throws IllegalArgumentException if {@code timeout} is zero or negative
         */
        public Builder timeout(Duration timeout) {
            Objects.requireNonNull(timeout, "timeout");
            if (timeout.isZero() || timeout.isNegative()) {
                throw new IllegalArgumentException("timeout must be positive");
            }
            this.timeout = timeout;
            return this;
        }

        /**
         * Sets the maximum accepted input PDF size.
         *
         * @param maxInputBytes maximum bytes, or {@code 0} for unlimited (default)
         * @return this builder
         * @throws IllegalArgumentException if negative
         */
        public Builder maxInputBytes(long maxInputBytes) {
            if (maxInputBytes < 0) {
                throw new IllegalArgumentException("maxInputBytes must not be negative");
            }
            this.maxInputBytes = maxInputBytes;
            return this;
        }

        /**
         * Sets the maximum accepted converted output size.
         *
         * @param maxOutputBytes maximum bytes, or {@code 0} for unlimited (default)
         * @return this builder
         * @throws IllegalArgumentException if negative
         */
        public Builder maxOutputBytes(long maxOutputBytes) {
            if (maxOutputBytes < 0) {
                throw new IllegalArgumentException("maxOutputBytes must not be negative");
            }
            this.maxOutputBytes = maxOutputBytes;
            return this;
        }

        /**
         * Sets the maximum captured stdout/stderr size per stream.
         *
         * @param maxProcessOutputBytes positive byte limit, default 1 MiB
         * @return this builder
         * @throws IllegalArgumentException if zero or negative
         */
        public Builder maxProcessOutputBytes(int maxProcessOutputBytes) {
            if (maxProcessOutputBytes <= 0) {
                throw new IllegalArgumentException("maxProcessOutputBytes must be positive");
            }
            this.maxProcessOutputBytes = maxProcessOutputBytes;
            return this;
        }

        /**
         * Creates a converter with the configured options.
         *
         * @return a new converter instance
         */
        public PdfAConverter build() {
            PdfAOptions options = new PdfAOptions(
                level, embedFonts, compress, downsampleImages, imageDpi,
                colorProfile, title, author, subject, creator,
                ghostscriptPath == null ? null : Path.of(ghostscriptPath), timeout,
                maxInputBytes, maxOutputBytes, maxProcessOutputBytes);
            return new PdfAConverter(options);
        }
    }

    /**
     * Converts a PDF file to PDF/A using the configured options.
     *
     * <p>Output is staged in the destination directory and atomically replaces
     * the target only after a non-empty successful conversion.
     *
     * @param input path to the source PDF
     * @param output path where the converted PDF should be written
     * @return conversion result containing the output path and any warnings
     * @throws NullPointerException if {@code input} or {@code output} is {@code null}
     * @throws IllegalStateException if this converter is closed
     * @throws PdfAException if the conversion fails
     */
    public ConversionResult convert(Path input, Path output) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(output, "output");
        enterOperation();
        try {
            return convertInternal(input, output);
        } finally {
            exitOperation();
        }
    }

    private ConversionResult convertInternal(Path input, Path output) {
        if (!Files.isRegularFile(input)) {
            throw new PdfAException(PdfAErrorCode.INPUT_NOT_FOUND, "Input file not found: " + input);
        }
        if (options.maxInputBytes > 0) {
            try {
                long size = Files.size(input);
                if (size > options.maxInputBytes) {
                    throw new PdfAException(PdfAErrorCode.INPUT_TOO_LARGE,
                        "Input file exceeds configured limit of "
                        + options.maxInputBytes + " bytes: " + size + " bytes");
                }
            } catch (IOException e) {
                throw new PdfAException(PdfAErrorCode.IO,
                    "Failed to inspect input file size: " + e.getMessage(), e);
            }
        }
        if (!options.level.isGhostscriptSupported()) {
            throw new PdfAException(PdfAErrorCode.CONFIGURATION,
                "The Ghostscript backend only supports PDF/A-1b, PDF/A-2b, and PDF/A-3b "
                    + "(requested " + options.level + ")");
        }

        Path ghostscript = ghostscriptLocator.resolve();
        IccProfile icc = resolveIcc(ghostscript);

        Path prefix = null;
        try {
            try {
                prefix = Files.createTempFile("pdfa-prefix-", ".ps");
                Files.write(prefix, GhostscriptArguments.buildPdfaPrefix(icc)
                    .getBytes(StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new PdfAException(PdfAErrorCode.IO,
                    "Failed to stage Ghostscript prefix: " + e.getMessage(), e);
            }

            try (OutputTransaction transaction = OutputTransaction.open(input, output)) {
                List<String> command = GhostscriptArguments.buildConvertCommand(
                    ghostscript, input, transaction.stagedPath(), prefix, options, icc);
                ProcessRunner.Result result = ProcessRunner.run(
                    command, options.timeout, options.maxProcessOutputBytes);
                if (result.timedOut) {
                    throw new PdfAException(PdfAErrorCode.GHOSTSCRIPT_TIMEOUT, result.stderr);
                }
                if (result.exitCode != 0) {
                    List<String> messages = GhostscriptMessages.meaningfulLines(result.stderr);
                    String detail = messages.isEmpty()
                        ? "Ghostscript exited with code " + result.exitCode
                        : String.join("; ", messages);
                    throw new PdfAException(PdfAErrorCode.GHOSTSCRIPT_FAILED,
                        "Conversion failed: " + detail);
                }
                checkOutputLimit(transaction.stagedPath());
                transaction.publish();
                List<String> warnings = GhostscriptMessages.meaningfulLines(result.stderr);
                return new ConversionResult(output.toString(), warnings);
            }
        } finally {
            if (prefix != null) {
                try {
                    Files.deleteIfExists(prefix);
                } catch (IOException ignored) {
                    // Best-effort cleanup.
                }
            }
        }
    }

    private void checkOutputLimit(Path stagedOutput) {
        if (options.maxOutputBytes <= 0) {
            return;
        }
        try {
            long size = Files.size(stagedOutput);
            if (size > options.maxOutputBytes) {
                throw new PdfAException(PdfAErrorCode.OUTPUT_TOO_LARGE,
                    "Converted output exceeds configured limit of "
                    + options.maxOutputBytes + " bytes: " + size + " bytes");
            }
        } catch (IOException e) {
            throw new PdfAException(PdfAErrorCode.IO,
                "Failed to inspect converted output size: " + e.getMessage(), e);
        }
    }

    private IccProfile resolveIcc(Path ghostscript) {
        IccProfile icc = cachedIccProfile;
        if (icc == null) {
            icc = IccProfile.resolve(ghostscript, options.colorProfile);
            cachedIccProfile = icc;
        }
        return icc;
    }

    /**
     * Converts an in-memory PDF document to PDF/A bytes.
     *
     * <p>Input and output are staged in a private temporary directory removed
     * after conversion.
     *
     * @param input PDF document bytes
     * @return converted PDF bytes and any warnings
     * @throws NullPointerException if {@code input} is {@code null}
     * @throws IllegalStateException if this converter is closed
     * @throws PdfAException if the conversion fails
     */
    public BlobConversionResult convert(byte[] input) {
        Objects.requireNonNull(input, "input");
        enterOperation();
        Path temporaryDirectory = null;
        try {
            if (input.length == 0) {
                throw new PdfAException(PdfAErrorCode.INVALID_PDF,
                    "Invalid PDF: Input PDF data is empty");
            }
            if (options.maxInputBytes > 0 && input.length > options.maxInputBytes) {
                throw new PdfAException(PdfAErrorCode.INPUT_TOO_LARGE,
                    "Input PDF exceeds configured limit of "
                    + options.maxInputBytes + " bytes: " + input.length + " bytes");
            }
            try {
                temporaryDirectory = Files.createTempDirectory("pdfa-blob-");
                Path inputFile = temporaryDirectory.resolve("input.pdf");
                Path outputFile = temporaryDirectory.resolve("output.pdf");
                Files.write(inputFile, input);
                ConversionResult result = convertInternal(inputFile, outputFile);
                byte[] data;
                try {
                    data = Files.readAllBytes(outputFile);
                } catch (IOException e) {
                    throw new PdfAException(PdfAErrorCode.IO,
                        "Failed to read converted output: " + e.getMessage(), e);
                }
                if (data.length == 0) {
                    throw new PdfAException(PdfAErrorCode.GHOSTSCRIPT_FAILED,
                        "Conversion produced an empty output");
                }
                return new BlobConversionResult(data, result.warnings());
            } catch (IOException e) {
                throw new PdfAException(PdfAErrorCode.IO,
                    "Blob conversion I/O failed: " + e.getMessage(), e);
            }
        } finally {
            if (temporaryDirectory != null) {
                deleteRecursively(temporaryDirectory);
            }
            exitOperation();
        }
    }

    private static void deleteRecursively(Path directory) {
        try (Stream<Path> paths = Files.walk(directory)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // Best-effort cleanup.
                }
            });
        } catch (IOException ignored) {
            // Best-effort cleanup.
        }
    }

    /**
     * Reads metadata and basic information from a PDF file.
     *
     * <p>This stateless operation does not require creating a converter, does
     * not require Ghostscript, and is not affected by converter lifecycle.
     *
     * @param input path to the PDF
     * @return information about the PDF
     * @throws NullPointerException if {@code input} is {@code null}
     * @throws PdfAException if information cannot be read
     */
    public static InfoResult readInfo(Path input) {
        Objects.requireNonNull(input, "input");
        if (!Files.isRegularFile(input)) {
            throw new PdfAException(PdfAErrorCode.INPUT_NOT_FOUND, "Input file not found: " + input);
        }
        return PdfMetadataReader.read(input);
    }

    /**
     * Reads metadata and basic information from a PDF file.
     *
     * @param input path to the PDF
     * @return information about the PDF
     * @throws NullPointerException if {@code input} is {@code null}
     * @throws IllegalStateException if this converter is closed
     * @throws PdfAException if information cannot be read
     */
    public InfoResult info(Path input) {
        Objects.requireNonNull(input, "input");
        enterOperation();
        try {
            return readInfo(input);
        } finally {
            exitOperation();
        }
    }

    private void enterOperation() {
        synchronized (lifecycleLock) {
            if (closed) {
                throw new IllegalStateException("Converter is closed");
            }
            activeOperations++;
        }
    }

    private void exitOperation() {
        synchronized (lifecycleLock) {
            activeOperations--;
            if (activeOperations == 0) {
                lifecycleLock.notifyAll();
            }
        }
    }

    /**
     * Marks this converter closed and waits for active operations to complete.
     *
     * <p>Calling this method more than once is safe. Operations started after
     * closing throw {@link IllegalStateException}.
     */
    @Override
    public void close() {
        synchronized (lifecycleLock) {
            if (closed) {
                return;
            }
            closed = true;
            boolean interrupted = false;
            while (activeOperations > 0) {
                try {
                    lifecycleLock.wait();
                } catch (InterruptedException e) {
                    interrupted = true;
                }
            }
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }
}

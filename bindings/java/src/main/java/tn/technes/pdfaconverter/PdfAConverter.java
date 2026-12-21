package tn.technes.pdfaconverter;

import com.sun.jna.Native;
import com.sun.jna.Pointer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Configures and runs PDF/A conversion and PDF information queries.
 *
 * <p>Instances are created with {@link #builder()}. A converter holds a native
 * resource and should be closed with a {@code try}-with-resources block.
 *
 * <p>On JDK 24 and later the JVM restricts native library loading by default
 * (JEP 472). Applications using this class on the class path should launch
 * with {@code --enable-native-access=ALL-UNNAMED}; executable JARs can use the
 * {@code Enable-Native-Access: ALL-UNNAMED} manifest attribute instead.
 *
 * <p>Instances are thread-safe: operations are synchronized and serialized.
 * {@link #close()} is idempotent and waits for any in-progress operation. Any
 * operation after close throws {@link IllegalStateException}.
 *
 * <p>{@link #convert(Path, Path)} and {@link #convert(byte[])} throw
 * {@link PdfAException} when the native backend reports an error; {@link #info(Path)}
 * throws {@link PdfAException} when information cannot be read.
 */
public final class PdfAConverter implements AutoCloseable {
    private static final String NATIVE_ENCODING = StandardCharsets.UTF_8.name();
    private static NativeLibrary NATIVE;

    private static synchronized NativeLibrary nativeLib() {
        if (NATIVE == null) {
            try {
                NATIVE = Native.load("pdfa_ffi", NativeLibrary.class);
            } catch (UnsatisfiedLinkError e) {
                throw new PdfAException("Failed to load native library 'pdfa_ffi' for "
                    + System.getProperty("os.name") + " ("
                    + System.getProperty("os.arch") + "). Ensure a matching native library "
                    + "is bundled in the JAR or available on java.library.path.", e);
            } catch (LinkageError | RuntimeException e) {
                if (isNativeAccessDenied(e)) {
                    throw new PdfAException("Native access is disabled for the PDF/A converter. "
                        + "Start the JVM with --enable-native-access=ALL-UNNAMED or add the "
                        + "Enable-Native-Access: ALL-UNNAMED manifest attribute to an executable JAR.",
                        e);
                }
                throw e;
            }
        }
        return NATIVE;
    }

    static boolean isNativeAccessDenied(Throwable failure) {
        Throwable current = failure;
        while (current != null) {
            if (current instanceof IllegalCallerException) {
                return true;
            }
            String message = current.getMessage();
            if (message != null) {
                String normalized = message.toLowerCase(Locale.ROOT);
                if (normalized.contains("native access")
                    || normalized.contains("restricted method")) {
                    return true;
                }
            }
            current = current.getCause();
        }
        return false;
    }

    /**
     * Returns the version of the native library.
     *
     * @return version string
     * @throws PdfAException if the native library cannot be loaded or returns no version
     */
    public static String version() {
        Pointer ptr = nativeLib().pdfa_converter_version();
        try {
            if (ptr == null) {
                throw new PdfAException("Native library returned no version string");
            }
            return ptr.getString(0, NATIVE_ENCODING);
        } finally {
            nativeLib().pdfa_free_string(ptr);
        }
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
     * enabled, and no color profile, document metadata, or custom Ghostscript
     * path. Optional values accept {@code null} to leave them unset.
     */
    public static final class Builder {
        private PdfALevel level = PdfALevel.PDFA_2B;
        private boolean embedFonts = true;
        private boolean compress = true;
        private String colorProfile;
        private String title;
        private String author;
        private String subject;
        private String creator;
        private String ghostscriptPath;

        Builder() {
        }

        /**
         * Sets the target PDF/A conformance level.
         *
         * <p>Note: the Ghostscript backend supports PDF/A-1b, PDF/A-2b, and
         * PDF/A-3b conversion.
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
         * Sets whether content compression should be enabled.
         *
         * @param compress {@code true} to enable compression, default {@code true}
         * @return this builder
         */
        public Builder compress(boolean compress) {
            this.compress = compress;
            return this;
        }

        /**
         * Sets the path to an ICC color profile.
         *
         * @param colorProfile path to an ICC profile, or {@code null} to leave unset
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
         * <p>When unset, the backend searches {@code PATH} and common
         * installation locations.
         *
         * @param ghostscriptPath path to the Ghostscript executable, or {@code null} for auto-detection
         * @return this builder
         */
        public Builder ghostscriptPath(Path ghostscriptPath) {
            this.ghostscriptPath = ghostscriptPath == null ? null : ghostscriptPath.toString();
            return this;
        }

        /**
         * Creates a converter with the configured options.
         *
         * @return a new converter instance that must be closed after use
         * @throws PdfAException if the native library cannot be loaded or the
         *     native converter cannot be created
         */
        public PdfAConverter build() {
            NativeLibrary.PdfAConversionOptions opts = new NativeLibrary.PdfAConversionOptions();
            opts.level = level.nativeValue;
            opts.embed_fonts = (byte) (embedFonts ? 1 : 0);
            opts.compress = (byte) (compress ? 1 : 0);
            opts.color_profile = colorProfile;
            opts.title = title;
            opts.author = author;
            opts.subject = subject;
            opts.creator = creator;
            opts.ghostscript_path = ghostscriptPath;
            opts.write();

            Pointer handle = nativeLib().pdfa_converter_new(opts);
            if (handle == null) {
                throw new PdfAException("Failed to create converter");
            }
            return new PdfAConverter(handle);
        }
    }

    private Pointer handle;

    PdfAConverter(Pointer handle) {
        this.handle = Objects.requireNonNull(handle, "handle");
    }

    private synchronized Pointer requireOpen() {
        if (handle == null) {
            throw new IllegalStateException("Converter is closed");
        }
        return handle;
    }

    /**
     * Converts a PDF file to PDF/A using the configured options.
     *
     * @param input path to the source PDF
     * @param output path where the converted PDF should be written
     * @return conversion result containing the output path and any warnings
     * @throws NullPointerException if {@code input} or {@code output} is {@code null}
     * @throws IllegalStateException if this converter is closed
     * @throws PdfAException if the conversion fails
     */
    public synchronized ConversionResult convert(Path input, Path output) {
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(output, "output");
        Pointer currentHandle = requireOpen();

        NativeLibrary.PdfAConversionResult nativeResult = new NativeLibrary.PdfAConversionResult();
        try {
            nativeLib().pdfa_converter_convert(
                currentHandle, input.toString(), output.toString(), nativeResult
            );
            nativeResult.read();

            String errorMessage = readString(nativeResult.error_message);
            if (nativeResult.success == 0) {
                throw new PdfAException(
                    errorMessage != null && !errorMessage.isEmpty()
                        ? errorMessage
                        : "Conversion failed"
                );
            }

            String outputPath = readString(nativeResult.output_path);
            if (outputPath == null) {
                throw new PdfAException("Native backend returned no output path");
            }
            return new ConversionResult(outputPath, readMessages(nativeResult.warnings));
        } finally {
            nativeLib().pdfa_converter_free_result(nativeResult);
        }
    }

    /**
     * Converts an in-memory PDF document to PDF/A bytes.
     *
     * <p>The library stages the input and output in a private temporary
     * directory and removes it on both success and failure, so callers do not
     * need to manage files. The entire PDF is held in memory; for large
     * documents consider {@link #convert(Path, Path)} to avoid the extra
     * memory copies.
     *
     * @param input PDF document bytes
     * @return converted PDF bytes and any warnings
     * @throws NullPointerException if {@code input} is {@code null}
     * @throws IllegalStateException if this converter is closed
     * @throws PdfAException if the conversion fails
     */
    public synchronized BlobConversionResult convert(byte[] input) {
        Objects.requireNonNull(input, "input");
        Pointer currentHandle = requireOpen();

        NativeLibrary.PdfABlobConversionResult nativeResult =
            new NativeLibrary.PdfABlobConversionResult();
        try {
            nativeLib().pdfa_converter_convert_bytes(
                currentHandle, input, input.length, nativeResult
            );
            nativeResult.read();

            String errorMessage = readString(nativeResult.error_message);
            if (nativeResult.success == 0) {
                throw new PdfAException(
                    errorMessage != null && !errorMessage.isEmpty()
                        ? errorMessage
                        : "Conversion failed"
                );
            }

            if (nativeResult.data == null || nativeResult.data_len <= 0) {
                throw new PdfAException("Native backend returned no output data");
            }
            if (nativeResult.data_len > Integer.MAX_VALUE) {
                throw new PdfAException("Converted PDF is too large to return as a byte array");
            }
            byte[] data = nativeResult.data.getByteArray(0, (int) nativeResult.data_len);
            return new BlobConversionResult(data, readMessages(nativeResult.warnings));
        } finally {
            nativeLib().pdfa_converter_free_blob_result(nativeResult);
        }
    }

    /**
     * Reads metadata and basic information from a PDF file.
     *
     * @param input path to the PDF
     * @return information about the PDF
     * @throws NullPointerException if {@code input} is {@code null}
     * @throws IllegalStateException if this converter is closed
     * @throws PdfAException if information cannot be read from the file
     */
    public synchronized InfoResult info(Path input) {
        Objects.requireNonNull(input, "input");
        Pointer currentHandle = requireOpen();

        NativeLibrary.PdfAInfoResult nativeResult = new NativeLibrary.PdfAInfoResult();
        try {
            nativeLib().pdfa_converter_info(currentHandle, input.toString(), nativeResult);
            nativeResult.read();

            String errorMessage = readString(nativeResult.error_message);
            if (errorMessage != null) {
                throw new PdfAException(errorMessage);
            }

            Boolean encrypted = nativeResult.is_encrypted < 0
                ? null
                : nativeResult.is_encrypted != 0;

            return new InfoResult(
                nativeResult.pages,
                readString(nativeResult.title),
                readString(nativeResult.author),
                readString(nativeResult.subject),
                readString(nativeResult.creator),
                readString(nativeResult.producer),
                readString(nativeResult.creation_date),
                encrypted,
                readLevel(nativeResult.pdf_a_level)
            );
        } finally {
            nativeLib().pdfa_converter_free_info_result(nativeResult);
        }
    }

    /**
     * Releases the native converter resources.
     *
     * <p>Calling this method more than once is safe. After closing, any call
     * to {@link #convert(Path, Path)} or {@link #info(Path)} throws
     * {@link IllegalStateException}.
     */
    @Override
    public synchronized void close() {
        if (handle != null) {
            Pointer currentHandle = handle;
            handle = null;
            nativeLib().pdfa_converter_free(currentHandle);
        }
    }

    private static String readString(Pointer pointer) {
        return pointer == null ? null : pointer.getString(0, NATIVE_ENCODING);
    }

    private static List<String> readMessages(Pointer pointer) {
        String value = readString(pointer);
        if (value == null || value.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> messages = new ArrayList<>();
        for (String line : value.split("\n")) {
            if (!line.isEmpty()) {
                messages.add(line);
            }
        }
        return Collections.unmodifiableList(messages);
    }

    private static PdfALevel readLevel(int value) {
        if (value < 0) {
            return null;
        }
        try {
            return PdfALevel.fromNative(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}

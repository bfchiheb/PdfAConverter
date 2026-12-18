package tn.technes.pdfaconverter;

import com.sun.jna.Native;
import com.sun.jna.Pointer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Configures and runs PDF/A conversion, validation, and PDF information queries.
 *
 * <p>Instances are created with {@link #builder()}. A converter holds a native
 * resource and should be closed with a {@code try}-with-resources block.
 *
 * <p>Instances are thread-safe: operations are synchronized and serialized.
 * {@link #close()} is idempotent and waits for any in-progress operation. Any
 * operation after close throws {@link IllegalStateException}.
 *
 * <h2>Error handling</h2>
 * <ul>
 *   <li>{@link #convert(Path, Path)} and {@link #info(Path)} throw
 *       {@link PdfAException} when the native backend reports an error.</li>
 *   <li>{@link #validate(Path)} returns a {@link ValidationResult}. A file that
 *       is not PDF/A compliant is represented by {@code valid() == false}
 *       rather than an exception.</li>
 * </ul>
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
            }
        }
        return NATIVE;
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
     * <p>Defaults: PDF/A-2b target level, validation disabled, font embedding
     * and compression enabled, and no color profile, document metadata, or
     * custom Ghostscript path. Optional values accept {@code null} to leave
     * them unset.
     *
     * <p>Some options are not yet applied by the current Ghostscript backend;
     * see the project README for current limitations.
     */
    public static final class Builder {
        private PdfALevel level = PdfALevel.PDFA_2B;
        private boolean validate;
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
         * @param level target level, default {@link PdfALevel#PDFA_2B}
         * @return this builder
         * @throws NullPointerException if {@code level} is {@code null}
         */
        public Builder level(PdfALevel level) {
            this.level = Objects.requireNonNull(level, "level");
            return this;
        }

        /**
         * Requests validation after conversion.
         *
         * <p>Note: the current Ghostscript backend accepts this flag but does
         * not yet perform post-conversion validation.
         *
         * @param validate whether to validate the converted output
         * @return this builder
         */
        public Builder validate(boolean validate) {
            this.validate = validate;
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
         * <p>Note: not yet applied by the current Ghostscript backend.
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
         * <p>Note: not yet applied by the current Ghostscript backend.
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
         * <p>Note: not yet applied by the current Ghostscript backend.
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
         * <p>Note: not yet applied by the current Ghostscript backend.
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
            opts.validate = (byte) (validate ? 1 : 0);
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
     * Validates a PDF file against the configured PDF/A level.
     *
     * @param input path to the PDF to validate
     * @return validation outcome; non-compliance is reported with
     *     {@link ValidationResult#valid()} returning {@code false}
     * @throws NullPointerException if {@code input} is {@code null}
     * @throws IllegalStateException if this converter is closed
     */
    public synchronized ValidationResult validate(Path input) {
        Objects.requireNonNull(input, "input");
        Pointer currentHandle = requireOpen();

        NativeLibrary.PdfAValidationResult nativeResult = new NativeLibrary.PdfAValidationResult();
        try {
            nativeLib().pdfa_converter_validate(currentHandle, input.toString(), nativeResult);
            nativeResult.read();

            return new ValidationResult(
                nativeResult.valid != 0,
                readString(nativeResult.error_message),
                readMessages(nativeResult.warnings),
                readLevel(nativeResult.pdf_a_level)
            );
        } finally {
            nativeLib().pdfa_converter_free_validation_result(nativeResult);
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
     * to {@link #convert(Path, Path)}, {@link #validate(Path)}, or
     * {@link #info(Path)} throws {@link IllegalStateException}.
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

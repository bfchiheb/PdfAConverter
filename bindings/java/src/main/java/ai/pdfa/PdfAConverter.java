package ai.pdfa;

import com.sun.jna.Native;
import com.sun.jna.Pointer;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Objects;

public class PdfAConverter implements AutoCloseable {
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

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private PdfALevel level = PdfALevel.PDFA_2B;
        private boolean validate;
        private boolean embedFonts = true;
        private boolean compress = true;
        private String colorProfile;
        private String title;
        private String author;
        private String subject;
        private String creator;

        Builder() {
        }

        public Builder level(PdfALevel level) {
            this.level = Objects.requireNonNull(level, "level");
            return this;
        }

        public Builder validate(boolean validate) {
            this.validate = validate;
            return this;
        }

        public Builder embedFonts(boolean embedFonts) {
            this.embedFonts = embedFonts;
            return this;
        }

        public Builder compress(boolean compress) {
            this.compress = compress;
            return this;
        }

        public Builder colorProfile(String colorProfile) {
            this.colorProfile = colorProfile;
            return this;
        }

        public Builder title(String title) {
            this.title = title;
            return this;
        }

        public Builder author(String author) {
            this.author = author;
            return this;
        }

        public Builder subject(String subject) {
            this.subject = subject;
            return this;
        }

        public Builder creator(String creator) {
            this.creator = creator;
            return this;
        }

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
            String outputPath = readString(nativeResult.output_path);

            return new ConversionResult(
                nativeResult.success != 0, errorMessage, outputPath
            );
        } finally {
            nativeLib().pdfa_converter_free_result(nativeResult);
        }
    }

    public synchronized ValidationResult validate(Path input) {
        Objects.requireNonNull(input, "input");
        Pointer currentHandle = requireOpen();

        NativeLibrary.PdfAValidationResult nativeResult = new NativeLibrary.PdfAValidationResult();
        try {
            nativeLib().pdfa_converter_validate(currentHandle, input.toString(), nativeResult);
            nativeResult.read();

            return new ValidationResult(
                nativeResult.valid != 0, readString(nativeResult.error_message)
            );
        } finally {
            nativeLib().pdfa_converter_free_validation_result(nativeResult);
        }
    }

    public synchronized InfoResult info(Path input) {
        Objects.requireNonNull(input, "input");
        Pointer currentHandle = requireOpen();

        NativeLibrary.PdfAInfoResult nativeResult = new NativeLibrary.PdfAInfoResult();
        try {
            nativeLib().pdfa_converter_info(currentHandle, input.toString(), nativeResult);
            nativeResult.read();

            return new InfoResult(
                nativeResult.pages,
                readString(nativeResult.title),
                readString(nativeResult.author),
                readString(nativeResult.error_message)
            );
        } finally {
            nativeLib().pdfa_converter_free_info_result(nativeResult);
        }
    }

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
}

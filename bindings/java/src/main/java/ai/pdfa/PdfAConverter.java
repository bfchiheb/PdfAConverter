package ai.pdfa;

import com.sun.jna.Native;
import com.sun.jna.Pointer;

import java.nio.file.Path;

public class PdfAConverter implements AutoCloseable {
    private static NativeLibrary NATIVE;

    private static synchronized NativeLibrary nativeLib() {
        if (NATIVE == null) {
            try {
                NATIVE = Native.load("pdfa_ffi", NativeLibrary.class);
            } catch (UnsatisfiedLinkError e) {
                throw new PdfAException("Failed to load native library 'pdfa_ffi'. " +
                    "Ensure it is on java.library.path.", e);
            }
        }
        return NATIVE;
    }

    public static String version() {
        Pointer ptr = nativeLib().pdfa_converter_version();
        try {
            return ptr.getString(0);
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
            this.level = level;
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

    private final Pointer handle;

    PdfAConverter(Pointer handle) {
        this.handle = handle;
    }

    public ConversionResult convert(Path input, Path output) {
        NativeLibrary.PdfAConversionResult nativeResult = new NativeLibrary.PdfAConversionResult();
        nativeLib().pdfa_converter_convert(
            handle, input.toString(), output.toString(), nativeResult
        );
        nativeResult.read();

        String errorMessage = null;
        if (nativeResult.error_message != null) {
            errorMessage = nativeResult.error_message.getString(0);
        }
        String outputPath = null;
        if (nativeResult.output_path != null) {
            outputPath = nativeResult.output_path.getString(0);
        }

        nativeLib().pdfa_converter_free_result(nativeResult);

        return new ConversionResult(
            nativeResult.success != 0, errorMessage, outputPath
        );
    }

    public ValidationResult validate(Path input) {
        NativeLibrary.PdfAValidationResult nativeResult = new NativeLibrary.PdfAValidationResult();
        nativeLib().pdfa_converter_validate(handle, input.toString(), nativeResult);
        nativeResult.read();

        String errorMessage = null;
        if (nativeResult.error_message != null) {
            errorMessage = nativeResult.error_message.getString(0);
        }

        nativeLib().pdfa_converter_free_validation_result(nativeResult);

        return new ValidationResult(
            nativeResult.valid != 0, errorMessage
        );
    }

    public InfoResult info(Path input) {
        NativeLibrary.PdfAInfoResult nativeResult = new NativeLibrary.PdfAInfoResult();
        nativeLib().pdfa_converter_info(handle, input.toString(), nativeResult);
        nativeResult.read();

        String title = null;
        if (nativeResult.title != null) {
            title = nativeResult.title.getString(0);
        }
        String author = null;
        if (nativeResult.author != null) {
            author = nativeResult.author.getString(0);
        }
        String errorMessage = null;
        if (nativeResult.error_message != null) {
            errorMessage = nativeResult.error_message.getString(0);
        }

        nativeLib().pdfa_converter_free_info_result(nativeResult);

        return new InfoResult(nativeResult.pages, title, author, errorMessage);
    }

    @Override
    public void close() {
        if (handle != null) {
            nativeLib().pdfa_converter_free(handle);
        }
    }
}

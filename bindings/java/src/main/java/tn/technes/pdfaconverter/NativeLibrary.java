package tn.technes.pdfaconverter;

import com.sun.jna.Library;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import java.util.Arrays;
import java.util.List;

interface NativeLibrary extends Library {

    // ── Level enum ────────────────────────────────────────────────────

    int PDFA_LEVEL_1B = 0;
    int PDFA_LEVEL_1A = 1;
    int PDFA_LEVEL_2B = 2;
    int PDFA_LEVEL_2A = 3;
    int PDFA_LEVEL_2U = 4;
    int PDFA_LEVEL_3B = 5;
    int PDFA_LEVEL_3A = 6;
    int PDFA_LEVEL_3U = 7;

    // ── Options struct ────────────────────────────────────────────────

    class PdfAConversionOptions extends Structure {
        public int level;
        public byte validate;
        public byte embed_fonts;
        public byte compress;
        public String color_profile;
        public String title;
        public String author;
        public String subject;
        public String creator;

        @Override
        protected List<String> getFieldOrder() {
            return Arrays.asList(
                "level", "validate", "embed_fonts", "compress",
                "color_profile", "title", "author", "subject", "creator"
            );
        }
    }

    // ── Result structs ────────────────────────────────────────────────

    class PdfAConversionResult extends Structure {
        public byte success;
        public Pointer error_message;
        public Pointer output_path;

        @Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("success", "error_message", "output_path");
        }
    }

    class PdfAValidationResult extends Structure {
        public byte valid;
        public Pointer error_message;

        @Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("valid", "error_message");
        }
    }

    class PdfAInfoResult extends Structure {
        public int pages;
        public byte has_title;
        public Pointer title;
        public byte has_author;
        public Pointer author;
        public Pointer error_message;

        @Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("pages", "has_title", "title", "has_author", "author", "error_message");
        }
    }

    // ── Functions ─────────────────────────────────────────────────────

    Pointer pdfa_converter_version();

    void pdfa_free_string(Pointer s);

    Pointer pdfa_converter_new(PdfAConversionOptions options);

    void pdfa_converter_free(Pointer converter);

    void pdfa_converter_convert(
        Pointer converter,
        String input_path,
        String output_path,
        PdfAConversionResult result
    );

    void pdfa_converter_free_result(PdfAConversionResult result);

    void pdfa_converter_validate(
        Pointer converter,
        String input_path,
        PdfAValidationResult result
    );

    void pdfa_converter_free_validation_result(PdfAValidationResult result);

    void pdfa_converter_info(
        Pointer converter,
        String input_path,
        PdfAInfoResult result
    );

    void pdfa_converter_free_info_result(PdfAInfoResult result);
}

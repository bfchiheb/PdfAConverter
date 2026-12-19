package tn.technes.pdfaconverter;

import com.sun.jna.Library;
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
        public byte embed_fonts;
        public byte compress;
        public String color_profile;
        public String title;
        public String author;
        public String subject;
        public String creator;
        public String ghostscript_path;

        @Override
        protected List<String> getFieldOrder() {
            return Arrays.asList(
                "level", "embed_fonts", "compress",
                "color_profile", "title", "author", "subject", "creator",
                "ghostscript_path"
            );
        }
    }

    // ── Result structs ────────────────────────────────────────────────

    class PdfAConversionResult extends Structure {
        public byte success;
        public Pointer error_message;
        public Pointer output_path;
        public Pointer warnings;

        @Override
        protected List<String> getFieldOrder() {
            return Arrays.asList("success", "error_message", "output_path", "warnings");
        }
    }

    class PdfABlobConversionResult extends Structure {
        public byte success;
        public Pointer data;
        public long data_len;
        public Pointer error_message;
        public Pointer warnings;

        @Override
        protected List<String> getFieldOrder() {
            return Arrays.asList(
                "success", "data", "data_len", "error_message", "warnings"
            );
        }
    }

    class PdfAInfoResult extends Structure {
        public int pages;
        public int is_encrypted;
        public int pdf_a_level;
        public Pointer title;
        public Pointer author;
        public Pointer subject;
        public Pointer creator;
        public Pointer producer;
        public Pointer creation_date;
        public Pointer error_message;

        @Override
        protected List<String> getFieldOrder() {
            return Arrays.asList(
                "pages", "is_encrypted", "pdf_a_level", "title", "author",
                "subject", "creator", "producer", "creation_date", "error_message"
            );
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

    void pdfa_converter_convert_bytes(
        Pointer converter,
        byte[] input_data,
        long input_len,
        PdfABlobConversionResult result
    );

    void pdfa_converter_free_blob_result(PdfABlobConversionResult result);

    void pdfa_converter_info(
        Pointer converter,
        String input_path,
        PdfAInfoResult result
    );

    void pdfa_converter_free_info_result(PdfAInfoResult result);
}

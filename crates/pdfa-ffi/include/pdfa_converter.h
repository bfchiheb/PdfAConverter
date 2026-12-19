#ifndef PDFA_CONVERTER_H
#define PDFA_CONVERTER_H

#include <stdbool.h>
#include <stdint.h>
#include <stddef.h>

#ifdef __cplusplus
extern "C" {
#endif

/* ── PDF/A conformance levels ─────────────────────────────────────── */
typedef enum {
    PDFA_LEVEL_1B = 0,
    PDFA_LEVEL_1A = 1,
    PDFA_LEVEL_2B = 2,
    PDFA_LEVEL_2A = 3,
    PDFA_LEVEL_2U = 4,
    PDFA_LEVEL_3B = 5,
    PDFA_LEVEL_3A = 6,
    PDFA_LEVEL_3U = 7,
} PdfALevel;

/* ── Opaque handle ────────────────────────────────────────────────── */
typedef struct PdfAConverter PdfAConverter;

/* ── Configuration ────────────────────────────────────────────────── */
typedef struct {
    PdfALevel level;             /* one of PDFA_LEVEL_*; invalid values fail creation */
    bool      embed_fonts;
    bool      compress;
    const char *color_profile;   /* nullable */
    const char *title;           /* nullable */
    const char *author;          /* nullable */
    const char *subject;         /* nullable */
    const char *creator;         /* nullable */
    const char *ghostscript_path;/* optional Ghostscript executable, nullable */
} PdfAConversionOptions;

/* ── Results ───────────────────────────────────────────────────────── */
/* Callers must zero-initialize result structs before passing them to an
   operation function. Strings returned in result structs are allocated by
   the library and must be released with the matching free function. */

typedef struct {
    bool   success;
    char  *error_message;   /* free with pdfa_converter_free_result */
    char  *output_path;     /* free with pdfa_converter_free_result */
    char  *warnings;        /* newline-separated; free with pdfa_converter_free_result */
} PdfAConversionResult;

typedef struct {
    bool    success;
    uint8_t *data;          /* converted PDF bytes; free with pdfa_converter_free_blob_result */
    size_t  data_len;       /* number of bytes in data; 0 when data is NULL */
    char   *error_message;  /* free with pdfa_converter_free_blob_result */
    char   *warnings;       /* newline-separated; free with pdfa_converter_free_blob_result */
} PdfABlobConversionResult;

typedef struct {
    int32_t pages;          /* -1 if unknown */
    int32_t is_encrypted;   /* -1 unknown, 0 no, 1 yes */
    int32_t pdf_a_level;    /* -1 if unknown, otherwise a PdfALevel value */
    char   *title;          /* free with pdfa_converter_free_info_result */
    char   *author;         /* free with pdfa_converter_free_info_result */
    char   *subject;        /* free with pdfa_converter_free_info_result */
    char   *creator;        /* free with pdfa_converter_free_info_result */
    char   *producer;       /* free with pdfa_converter_free_info_result */
    char   *creation_date;  /* free with pdfa_converter_free_info_result */
    char   *error_message;  /* free with pdfa_converter_free_info_result */
} PdfAInfoResult;

/* ── Lifecycle ─────────────────────────────────────────────────────── */

/* Returns the library version string (must be freed with pdfa_free_string). */
char *pdfa_converter_version(void);

/* Free a string allocated by any pdfa_converter_* function. NULL is safe. */
void pdfa_free_string(char *s);

/* Create a new converter. options must not be NULL and options->level must be
   a valid PDF/A level. Returns NULL on failure. */
PdfAConverter *pdfa_converter_new(const PdfAConversionOptions *options);

/* Destroy a converter created with pdfa_converter_new. NULL is safe. */
void pdfa_converter_free(PdfAConverter *converter);

/* ── Operations ────────────────────────────────────────────────────── */

/* Convert a PDF to PDF/A. result must not be NULL. Null paths are reported as
   a failed result. The caller must call pdfa_converter_free_result. */
void pdfa_converter_convert(
    PdfAConverter         *converter,
    const char            *input_path,
    const char            *output_path,
    PdfAConversionResult  *result
);

/* Free strings inside a PdfAConversionResult and reset them to NULL. */
void pdfa_converter_free_result(PdfAConversionResult *result);

/* Convert in-memory PDF bytes to PDF/A bytes. The library owns and removes
   all temporary files on success and failure. result must not be NULL. Null
   converter or data pointers are reported as a failed result. On success,
   result->data holds result->data_len bytes owned by the library. The caller
   must call pdfa_converter_free_blob_result. */
void pdfa_converter_convert_bytes(
    PdfAConverter             *converter,
    const uint8_t             *input_data,
    size_t                     input_len,
    PdfABlobConversionResult  *result
);

/* Free the buffer and strings inside a PdfABlobConversionResult and reset
   them to zero/NULL. */
void pdfa_converter_free_blob_result(PdfABlobConversionResult *result);

/* Extract info from a PDF file. result must not be NULL. Null paths are
   reported as an error result. The caller must call
   pdfa_converter_free_info_result. */
void pdfa_converter_info(
    PdfAConverter  *converter,
    const char     *input_path,
    PdfAInfoResult *result
);

/* Free strings inside a PdfAInfoResult and reset them to NULL. */
void pdfa_converter_free_info_result(PdfAInfoResult *result);

#ifdef __cplusplus
}
#endif

#endif /* PDFA_CONVERTER_H */

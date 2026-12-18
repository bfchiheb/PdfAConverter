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
    PdfALevel level;
    bool      validate;
    bool      embed_fonts;
    bool      compress;
    const char *color_profile;
    const char *title;
    const char *author;
    const char *subject;
    const char *creator;
} PdfAConversionOptions;

/* ── Results ───────────────────────────────────────────────────────── */
typedef struct {
    bool   success;
    char  *error_message;   /* free with pdfa_converter_free_result */
    char  *output_path;     /* free with pdfa_converter_free_result */
} PdfAConversionResult;

typedef struct {
    bool   valid;
    char  *error_message;   /* free with pdfa_converter_free_validation_result */
} PdfAValidationResult;

typedef struct {
    int32_t pages;          /* -1 if unknown */
    bool    has_title;
    char   *title;          /* free with pdfa_converter_free_info_result */
    bool    has_author;
    char   *author;         /* free with pdfa_converter_free_info_result */
    char   *error_message;  /* free with pdfa_converter_free_info_result */
} PdfAInfoResult;

/* ── Lifecycle ─────────────────────────────────────────────────────── */

/* Returns the library version string (must be freed with pdfa_free_string). */
char *pdfa_converter_version(void);

/* Free a string allocated by any pdfa_converter_* function. */
void pdfa_free_string(char *s);

/* Create a new converter.  options must not be NULL.
   Returns NULL on failure. */
PdfAConverter *pdfa_converter_new(const PdfAConversionOptions *options);

/* Destroy a converter created with pdfa_converter_new. */
void pdfa_converter_free(PdfAConverter *converter);

/* ── Operations ────────────────────────────────────────────────────── */

/* Convert a PDF to PDF/A.  result must not be NULL. */
void pdfa_converter_convert(
    PdfAConverter         *converter,
    const char            *input_path,
    const char            *output_path,
    PdfAConversionResult  *result
);

/* Free strings inside a PdfAConversionResult. */
void pdfa_converter_free_result(PdfAConversionResult *result);

/* Validate a PDF against a PDF/A level.  result must not be NULL. */
void pdfa_converter_validate(
    PdfAConverter         *converter,
    const char            *input_path,
    PdfAValidationResult  *result
);

/* Free strings inside a PdfAValidationResult. */
void pdfa_converter_free_validation_result(PdfAValidationResult *result);

/* Extract info from a PDF file.  result must not be NULL. */
void pdfa_converter_info(
    PdfAConverter  *converter,
    const char     *input_path,
    PdfAInfoResult *result
);

/* Free strings inside a PdfAInfoResult. */
void pdfa_converter_free_info_result(PdfAInfoResult *result);

#ifdef __cplusplus
}
#endif

#endif /* PDFA_CONVERTER_H */
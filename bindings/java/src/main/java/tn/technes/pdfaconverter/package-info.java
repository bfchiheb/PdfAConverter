/**
 * Java bindings for the PDF/A converter.
 *
 * <p>Use {@link tn.technes.pdfaconverter.PdfAConverter#builder()} to configure and create a
 * converter instance, then call {@code convert}, {@code validate}, or
 * {@code info}. Converters hold a native resource and should be closed with a
 * {@code try}-with-resources block.
 *
 * <h2>Error handling</h2>
 * <ul>
 *   <li>{@link tn.technes.pdfaconverter.PdfAException} is thrown when an operation cannot be
 *       completed, including native library loading failures, conversion
 *       failures, and failures reading PDF information.</li>
 *   <li>{@link tn.technes.pdfaconverter.ValidationResult} reports validation outcomes. A file
 *       that is not PDF/A compliant is represented by {@code valid() == false}
 *       rather than an exception.</li>
 *   <li>Null arguments throw {@link java.lang.NullPointerException}. Operations
 *       on a closed converter throw {@link java.lang.IllegalStateException}.</li>
 * </ul>
 *
 * <h2>Thread safety</h2>
 * <p>Methods on {@link tn.technes.pdfaconverter.PdfAConverter} are synchronized. A converter
 * instance may be shared between threads, though operations on the same
 * instance are serialized. {@code close()} is idempotent.
 *
 * <h2>Backend availability</h2>
 * <p>The native library is bundled for Linux x86-64 and loaded automatically.
 * Ghostscript must be installed or supplied with
 * {@link tn.technes.pdfaconverter.PdfAConverter.Builder#ghostscriptPath(java.nio.file.Path)}.
 */
package tn.technes.pdfaconverter;

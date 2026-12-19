/**
 * Java bindings for the PDF/A converter.
 *
 * <p>Use {@link tn.technes.pdfaconverter.PdfAConverter#builder()} to configure
 * and create a converter instance, then call {@code convert} (with file paths
 * or PDF bytes) or {@code info}. Converters hold a native resource and should
 * be closed with a {@code try}-with-resources block.
 *
 * <h2>Error handling</h2>
 * <ul>
 *   <li>{@link tn.technes.pdfaconverter.PdfAException} is thrown when an
 *       operation cannot be completed, including native library loading
 *       failures, conversion failures, and failures reading PDF information.</li>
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
 * <p>Native libraries are bundled for Linux x86-64, Linux ARM64, macOS Intel,
 * macOS Apple Silicon, and Windows x86-64, and are extracted and loaded
 * automatically for the current platform.
 * Ghostscript must be installed or supplied with
 * {@link tn.technes.pdfaconverter.PdfAConverter.Builder#ghostscriptPath(java.nio.file.Path)}.
 */
package tn.technes.pdfaconverter;

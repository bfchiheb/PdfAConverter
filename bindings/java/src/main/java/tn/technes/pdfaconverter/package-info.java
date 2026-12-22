/**
 * Pure-Java PDF/A converter backed by an external Ghostscript executable.
 *
 * <p>Use {@link tn.technes.pdfaconverter.PdfAConverter#builder()} to configure
 * and create a converter instance, then call {@code convert} (with file paths
 * or PDF bytes) or {@code info}. Converters should be closed with a
 * {@code try}-with-resources block.
 *
 * <h2>Error handling</h2>
 * <ul>
 *   <li>{@link tn.technes.pdfaconverter.PdfAException} is thrown when an
 *       operation cannot be completed, including Ghostscript discovery or
 *       execution failures, conversion failures, and failures reading PDF
 *       information.</li>
 *   <li>Null arguments throw {@link java.lang.NullPointerException}. Operations
 *       on a closed converter throw {@link java.lang.IllegalStateException}.</li>
 * </ul>
 *
 * <h2>Thread safety</h2>
 * <p>Independent conversion and information operations may run concurrently.
 * {@code close()} is idempotent and waits for active operations to finish.
 *
 * <h2>Backend availability</h2>
 * <p>Ghostscript must be installed on {@code PATH}, supplied with
 * {@link tn.technes.pdfaconverter.PdfAConverter.Builder#ghostscriptPath(java.nio.file.Path)},
 * or configured through the {@code GS_PATH} environment variable.
 */
package tn.technes.pdfaconverter;

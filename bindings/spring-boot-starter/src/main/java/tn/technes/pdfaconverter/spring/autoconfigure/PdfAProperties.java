package tn.technes.pdfaconverter.spring.autoconfigure;

import org.springframework.boot.context.properties.ConfigurationProperties;
import tn.technes.pdfaconverter.PdfAConverter;
import tn.technes.pdfaconverter.PdfALevel;

import java.nio.file.Path;

/**
 * Configuration properties for the PDF/A Converter Spring Boot starter.
 *
 * <p>All properties use the {@code pdfa} prefix and support Spring Boot's
 * relaxed binding, including kebab-case, camelCase, and environment variables
 * such as {@code PDFACONVERTER_LEVEL} or {@code PDFACONVERTER_GHOSTSCRIPT_PATH}.
 *
 * <pre>{@code
 * pdfaconverter.level=2b
 * pdfaconverter.embed-fonts=true
 * pdfaconverter.compress=true
 * pdfaconverter.ghostscript-path=/usr/bin/gs
 * pdfaconverter.title=Annual Report
 * }</pre>
 */
@ConfigurationProperties(prefix = "pdfaconverter")
public class PdfAProperties {

    /**
     * Creates a new properties instance with default values.
     */
    public PdfAProperties() {
    }

    /**
     * Target PDF/A conformance level. Supported values are {@code 1b},
     * {@code 2b}, and {@code 3b} (also accepted as {@code PDFA_1B},
     * {@code PDFA_2B}, {@code PDFA_3B}, or PDF/A names such as
     * {@code PDF/A-2b}).
     */
    private PdfALevel level = PdfALevel.PDFA_2B;

    /** Whether all fonts should be embedded. */
    private boolean embedFonts = true;

    /** Whether page-content and image compression should be enabled. */
    private boolean compress = true;

    /** Whether images should be downsampled to {@link #imageDpi}. */
    private boolean downsampleImages;

    /** Image resolution in DPI used when downsampling is enabled. */
    private int imageDpi = PdfAConverter.DEFAULT_IMAGE_DPI;

    /** Path to a custom ICC color profile, or {@code null} for auto-detection. */
    private String colorProfile;

    /** Document title metadata, or {@code null} to leave unchanged. */
    private String title;

    /** Document author metadata, or {@code null} to leave unchanged. */
    private String author;

    /** Document subject metadata, or {@code null} to leave unchanged. */
    private String subject;

    /** Document creator metadata, or {@code null} to leave unchanged. */
    private String creator;

    /** Explicit Ghostscript executable path, or {@code null} for auto-detection. */
    private Path ghostscriptPath;

    /**
     * Returns the target PDF/A conformance level.
     *
     * @return target level, default {@link PdfALevel#PDFA_2B}
     */
    public PdfALevel getLevel() {
        return level;
    }

    /**
     * Sets the target PDF/A conformance level.
     *
     * @param level target level
     */
    public void setLevel(PdfALevel level) {
        this.level = level;
    }

    /**
     * Returns whether font embedding is enabled.
     *
     * @return {@code true} if all fonts should be embedded
     */
    public boolean isEmbedFonts() {
        return embedFonts;
    }

    /**
     * Sets whether font embedding is enabled.
     *
     * @param embedFonts {@code true} to embed fonts
     */
    public void setEmbedFonts(boolean embedFonts) {
        this.embedFonts = embedFonts;
    }

    /**
     * Returns whether compression is enabled.
     *
     * @return {@code true} if content compression should be enabled
     */
    public boolean isCompress() {
        return compress;
    }

    /**
     * Sets whether compression is enabled.
     *
     * @param compress {@code true} to enable compression
     */
    public void setCompress(boolean compress) {
        this.compress = compress;
    }

    /**
     * Returns whether image downsampling is enabled.
     *
     * @return {@code true} if images should be downsampled
     */
    public boolean isDownsampleImages() {
        return downsampleImages;
    }

    /**
     * Sets whether images should be downsampled.
     *
     * @param downsampleImages {@code true} to downsample images
     */
    public void setDownsampleImages(boolean downsampleImages) {
        this.downsampleImages = downsampleImages;
    }

    /**
     * Returns the image resolution used when downsampling is enabled.
     *
     * @return resolution in DPI
     */
    public int getImageDpi() {
        return imageDpi;
    }

    /**
     * Sets the image resolution used when downsampling is enabled.
     *
     * @param imageDpi resolution in DPI from {@value PdfAConverter#MIN_IMAGE_DPI}
     *     to {@value PdfAConverter#MAX_IMAGE_DPI}
     */
    public void setImageDpi(int imageDpi) {
        this.imageDpi = imageDpi;
    }

    /**
     * Returns the configured ICC color profile path.
     *
     * @return color profile path, or {@code null} for auto-detection
     */
    public String getColorProfile() {
        return colorProfile;
    }

    /**
     * Sets the ICC color profile path.
     *
     * @param colorProfile color profile path, or {@code null} for auto-detection
     */
    public void setColorProfile(String colorProfile) {
        this.colorProfile = colorProfile;
    }

    /**
     * Returns the document title metadata.
     *
     * @return title, or {@code null} if unset
     */
    public String getTitle() {
        return title;
    }

    /**
     * Sets the document title metadata.
     *
     * @param title title, or {@code null} to leave unchanged
     */
    public void setTitle(String title) {
        this.title = title;
    }

    /**
     * Returns the document author metadata.
     *
     * @return author, or {@code null} if unset
     */
    public String getAuthor() {
        return author;
    }

    /**
     * Sets the document author metadata.
     *
     * @param author author, or {@code null} to leave unchanged
     */
    public void setAuthor(String author) {
        this.author = author;
    }

    /**
     * Returns the document subject metadata.
     *
     * @return subject, or {@code null} if unset
     */
    public String getSubject() {
        return subject;
    }

    /**
     * Sets the document subject metadata.
     *
     * @param subject subject, or {@code null} to leave unchanged
     */
    public void setSubject(String subject) {
        this.subject = subject;
    }

    /**
     * Returns the document creator metadata.
     *
     * @return creator, or {@code null} if unset
     */
    public String getCreator() {
        return creator;
    }

    /**
     * Sets the document creator metadata.
     *
     * @param creator creator, or {@code null} to leave unchanged
     */
    public void setCreator(String creator) {
        this.creator = creator;
    }

    /**
     * Returns the explicit Ghostscript executable path.
     *
     * @return Ghostscript path, or {@code null} for auto-detection
     */
    public Path getGhostscriptPath() {
        return ghostscriptPath;
    }

    /**
     * Sets the explicit Ghostscript executable path.
     *
     * @param ghostscriptPath Ghostscript path, or {@code null} for auto-detection
     */
    public void setGhostscriptPath(Path ghostscriptPath) {
        this.ghostscriptPath = ghostscriptPath;
    }
}

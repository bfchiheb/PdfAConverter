package tn.technes.pdfaconverter;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;

final class PdfAOptions {
    final PdfALevel level;
    final boolean embedFonts;
    final boolean compress;
    final boolean downsampleImages;
    final int imageDpi;
    final String colorProfile;
    final String title;
    final String author;
    final String subject;
    final String creator;
    final Path ghostscriptPath;
    final Duration timeout;
    final long maxInputBytes;
    final long maxOutputBytes;
    final int maxProcessOutputBytes;

    PdfAOptions(PdfALevel level, boolean embedFonts, boolean compress,
                boolean downsampleImages, int imageDpi, String colorProfile,
                String title, String author, String subject, String creator,
                Path ghostscriptPath, Duration timeout,
                long maxInputBytes, long maxOutputBytes, int maxProcessOutputBytes) {
        this.level = Objects.requireNonNull(level, "level");
        this.embedFonts = embedFonts;
        this.compress = compress;
        this.downsampleImages = downsampleImages;
        this.imageDpi = imageDpi;
        this.colorProfile = colorProfile;
        this.title = title;
        this.author = author;
        this.subject = subject;
        this.creator = creator;
        this.ghostscriptPath = ghostscriptPath;
        this.timeout = Objects.requireNonNull(timeout, "timeout");
        this.maxInputBytes = maxInputBytes;
        this.maxOutputBytes = maxOutputBytes;
        this.maxProcessOutputBytes = maxProcessOutputBytes;
    }
}

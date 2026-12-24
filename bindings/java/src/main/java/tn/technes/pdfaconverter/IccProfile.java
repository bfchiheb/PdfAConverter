package tn.technes.pdfaconverter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

final class IccProfile {
    enum ColorSpace {
        GRAY("Gray", 1),
        RGB("RGB", 3),
        CMYK("CMYK", 4);

        final String conversionStrategy;
        final int components;

        ColorSpace(String conversionStrategy, int components) {
            this.conversionStrategy = conversionStrategy;
            this.components = components;
        }
    }

    private static final int HEADER_SIZE = 128;
    private static final int TAG_ENTRY_SIZE = 12;
    private static final int MAX_IDENTIFIER_LENGTH = 255;

    final Path path;
    final ColorSpace colorSpace;
    final String outputConditionIdentifier;

    private IccProfile(Path path, ColorSpace colorSpace, String outputConditionIdentifier) {
        this.path = path;
        this.colorSpace = colorSpace;
        this.outputConditionIdentifier = outputConditionIdentifier;
    }

    static IccProfile resolve(Path ghostscript, String configured) {
        if (configured != null) {
            Path path = Path.of(configured);
            if (!Files.isRegularFile(path)) {
                throw new PdfAException(PdfAErrorCode.CONFIGURATION,
                    "ICC color profile not found: " + path);
            }
            ParsedProfile parsed = inspect(path);
            String identifier = parsed.description;
            if (identifier == null || identifier.isEmpty()) {
                identifier = fallbackIdentifier(path);
            }
            return new IccProfile(path, parsed.colorSpace, identifier);
        }

        for (Path candidate : candidateProfiles(ghostscript)) {
            if (!Files.isRegularFile(candidate)) {
                continue;
            }
            try {
                ParsedProfile parsed = inspect(candidate);
                if (parsed.colorSpace == ColorSpace.RGB) {
                    return new IccProfile(candidate, ColorSpace.RGB, "sRGB");
                }
            } catch (PdfAException ignored) {
                // A broken candidate in a lookup directory must not hide a valid one.
            }
        }
        throw new PdfAException(PdfAErrorCode.CONFIGURATION,
            "No valid sRGB ICC profile found for PDF/A output intent. "
                + "Install Ghostscript's ICC profiles or set colorProfile explicitly.");
    }

    private static ParsedProfile inspect(Path path) {
        try {
            byte[] bytes = Files.readAllBytes(path);
            return parse(bytes, path);
        } catch (IOException e) {
            throw new PdfAException(PdfAErrorCode.IO,
                "Failed to read ICC color profile " + path + ": " + e.getMessage(), e);
        }
    }

    private static ParsedProfile parse(byte[] bytes, Path path) {
        try {
            if (bytes.length < HEADER_SIZE) {
                throw new IllegalArgumentException("file is shorter than the 128-byte ICC header");
            }
            long declaredSize = readUInt32(bytes, 0);
            if (declaredSize < HEADER_SIZE || declaredSize > bytes.length) {
                throw new IllegalArgumentException(
                    "declared profile size " + declaredSize
                        + " is inconsistent with file size " + bytes.length);
            }
            if (!matches(bytes, 36, "acsp")) {
                throw new IllegalArgumentException("missing 'acsp' profile signature");
            }
            ColorSpace colorSpace = parseColorSpace(bytes, 16);
            String description = parseDescription(bytes, (int) declaredSize);
            return new ParsedProfile(colorSpace, description);
        } catch (IllegalArgumentException e) {
            throw new PdfAException(PdfAErrorCode.CONFIGURATION,
                "Invalid ICC color profile " + path + ": " + e.getMessage(), e);
        }
    }

    private static ColorSpace parseColorSpace(byte[] bytes, int offset) {
        if (matches(bytes, offset, "GRAY")) {
            return ColorSpace.GRAY;
        }
        if (matches(bytes, offset, "RGB ")) {
            return ColorSpace.RGB;
        }
        if (matches(bytes, offset, "CMYK")) {
            return ColorSpace.CMYK;
        }
        String value = new String(bytes, offset, 4, StandardCharsets.ISO_8859_1);
        throw new IllegalArgumentException(
            "unsupported color space '" + value + "' (supported: GRAY, RGB, CMYK)");
    }

    private static String parseDescription(byte[] bytes, int declaredSize) {
        if (declaredSize < HEADER_SIZE + 4) {
            return null;
        }
        long tagCount = readUInt32(bytes, HEADER_SIZE);
        for (long index = 0; index < tagCount; index++) {
            long entryOffsetLong = HEADER_SIZE + 4L + index * TAG_ENTRY_SIZE;
            if (entryOffsetLong + TAG_ENTRY_SIZE > declaredSize) {
                break;
            }
            int entryOffset = (int) entryOffsetLong;
            if (!matches(bytes, entryOffset, "desc")) {
                continue;
            }
            long tagOffsetLong = readUInt32(bytes, entryOffset + 4);
            long tagSizeLong = readUInt32(bytes, entryOffset + 8);
            long tagEnd = tagOffsetLong + tagSizeLong;
            if (tagOffsetLong < 0 || tagSizeLong < 12 || tagEnd > declaredSize) {
                continue;
            }
            int tagOffset = (int) tagOffsetLong;
            if (!matches(bytes, tagOffset, "desc")) {
                continue;
            }
            long asciiCount = readUInt32(bytes, tagOffset + 8);
            long asciiEnd = tagOffset + 12L + asciiCount;
            if (asciiCount == 0 || asciiEnd > tagOffset + tagSizeLong) {
                continue;
            }
            String value = new String(bytes, tagOffset + 12, (int) asciiCount, StandardCharsets.UTF_8)
                .replace("\0", "")
                .trim();
            String sanitized = sanitizeIdentifier(value);
            if (!sanitized.isEmpty()) {
                return sanitized;
            }
        }
        return null;
    }

    static String sanitizeIdentifier(String value) {
        String collapsed = value
            .codePoints()
            .map(codePoint -> Character.isISOControl(codePoint) ? ' ' : codePoint)
            .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
            .toString()
            .trim()
            .replaceAll("\\s+", " ");
        if (collapsed.length() > MAX_IDENTIFIER_LENGTH) {
            return collapsed.substring(0, MAX_IDENTIFIER_LENGTH);
        }
        return collapsed;
    }

    private static String fallbackIdentifier(Path path) {
        Path fileName = path.getFileName();
        if (fileName == null) {
            return "Custom ICC profile";
        }
        String name = fileName.toString();
        int dot = name.lastIndexOf('.');
        if (dot > 0) {
            name = name.substring(0, dot);
        }
        String sanitized = sanitizeIdentifier(name);
        return sanitized.isEmpty() ? "Custom ICC profile" : sanitized;
    }

    private static List<Path> candidateProfiles(Path ghostscript) {
        List<Path> candidates = new ArrayList<>();
        Path parent = ghostscript.toAbsolutePath().getParent();
        if (parent != null) {
            candidates.add(parent.resolve("iccprofiles").resolve("srgb.icc"));
            candidates.add(parent.resolve("..").resolve("iccprofiles").resolve("srgb.icc").normalize());
            candidates.add(parent.resolve("..").resolve("share").resolve("ghostscript")
                .resolve("iccprofiles").resolve("srgb.icc").normalize());
        }

        try {
            ProcessRunner.Result result = ProcessRunner.run(
                List.of(ghostscript.toString(), "-h"), Duration.ofSeconds(5));
            for (String line : result.stdout.split("\\R")) {
                for (String part : line.split(":")) {
                    String value = part.trim();
                    if (!value.startsWith("/")) {
                        continue;
                    }
                    Path directory = Path.of(value);
                    if (!Files.isDirectory(directory)) {
                        continue;
                    }
                    candidates.add(directory.resolve("srgb.icc"));
                    candidates.add(directory.resolve("iccprofiles").resolve("srgb.icc"));
                    Path parentDir = directory.getParent();
                    if (parentDir != null) {
                        candidates.add(parentDir.resolve("iccprofiles").resolve("srgb.icc"));
                    }
                }
            }
        } catch (RuntimeException ignored) {
            // Fall through to well-known installation paths.
        }

        for (String path : new String[]{
            "/usr/share/color/icc/ghostscript/srgb.icc",
            "/usr/local/share/color/icc/ghostscript/srgb.icc",
            "/opt/homebrew/share/color/icc/ghostscript/srgb.icc",
            "/usr/share/ghostscript/iccprofiles/srgb.icc",
            "/usr/local/share/ghostscript/iccprofiles/srgb.icc",
            "/usr/share/color/icc/ghostscript/default_rgb.icc"
        }) {
            candidates.add(Path.of(path));
        }
        return candidates;
    }

    private static long readUInt32(byte[] bytes, int offset) {
        if (offset < 0 || offset + 4 > bytes.length) {
            throw new IllegalArgumentException("truncated ICC profile");
        }
        return ((long) (bytes[offset] & 0xff) << 24)
            | ((long) (bytes[offset + 1] & 0xff) << 16)
            | ((long) (bytes[offset + 2] & 0xff) << 8)
            | (long) (bytes[offset + 3] & 0xff);
    }

    private static boolean matches(byte[] bytes, int offset, String ascii) {
        if (offset < 0 || offset + ascii.length() > bytes.length) {
            return false;
        }
        for (int i = 0; i < ascii.length(); i++) {
            if ((bytes[offset + i] & 0xff) != ascii.charAt(i)) {
                return false;
            }
        }
        return true;
    }

    private static final class ParsedProfile {
        final ColorSpace colorSpace;
        final String description;

        ParsedProfile(ColorSpace colorSpace, String description) {
            this.colorSpace = colorSpace;
            this.description = description;
        }
    }
}

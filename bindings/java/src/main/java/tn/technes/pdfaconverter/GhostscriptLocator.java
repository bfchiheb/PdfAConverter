package tn.technes.pdfaconverter;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class GhostscriptLocator {
    private final Path configuredPath;
    private volatile Path resolvedPath;

    GhostscriptLocator(Path configuredPath) {
        this.configuredPath = configuredPath;
    }

    Path resolve() {
        Path cached = resolvedPath;
        if (cached != null) {
            return cached;
        }
        Path resolved = locate();
        resolvedPath = resolved;
        return resolved;
    }

    private Path locate() {
        if (configuredPath != null) {
            if (Files.isRegularFile(configuredPath)) {
                return configuredPath;
            }
            throw new PdfAException(PdfAErrorCode.GHOSTSCRIPT_NOT_FOUND,
                "Configured Ghostscript executable not found: " + configuredPath);
        }

        String envPath = System.getenv("GS_PATH");
        if (envPath != null && !envPath.trim().isEmpty()) {
            Path candidate = Path.of(envPath.trim());
            if (Files.isRegularFile(candidate)) {
                return candidate;
            }
        }

        for (Path candidate : pathCandidates()) {
            if (isExecutableFile(candidate)) {
                return candidate;
            }
        }
        for (Path candidate : commonPaths()) {
            if (isExecutableFile(candidate)) {
                return candidate;
            }
        }

        throw new PdfAException(PdfAErrorCode.GHOSTSCRIPT_NOT_FOUND,
            "Ghostscript executable not found. Install Ghostscript or configure ghostscriptPath.");
    }

    private static List<Path> pathCandidates() {
        List<Path> candidates = new ArrayList<>();
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) {
            return candidates;
        }
        for (String directory : pathEnv.split(java.util.regex.Pattern.quote(File.pathSeparator))) {
            if (directory.isEmpty()) {
                continue;
            }
            Path dir = Path.of(directory);
            for (String name : executableNames()) {
                candidates.add(dir.resolve(name));
            }
        }
        return candidates;
    }

    private static boolean isExecutableFile(Path path) {
        return Files.isRegularFile(path) && (isWindows() || Files.isExecutable(path));
    }

    private static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    private static String[] executableNames() {
        if (isWindows()) {
            return new String[]{"gswin64c.exe", "gswin32c.exe", "gs.exe"};
        }
        return new String[]{"gs"};
    }

    private static List<Path> commonPaths() {
        List<Path> paths = new ArrayList<>();
        if (isWindows()) {
            String programFiles = System.getenv("ProgramFiles");
            String programFilesX86 = System.getenv("ProgramFiles(x86)");
            String[] versions = {
                "10.06.0", "10.05.0", "10.04.0", "10.03.0", "10.02.0", "10.01.2",
                "10.01.1", "10.01.0", "10.00.0", "9.56.1", "9.55.0", "9.54.0",
                "9.53.3", "9.52", "9.50", "9.27"
            };
            for (String version : versions) {
                if (programFiles != null) {
                    paths.add(Path.of(programFiles, "gs", version, "bin", "gswin64c.exe"));
                }
                if (programFilesX86 != null) {
                    paths.add(Path.of(programFilesX86, "gs", version, "bin", "gswin32c.exe"));
                }
            }
        } else {
            for (String path : new String[]{
                "/usr/bin/gs", "/usr/local/bin/gs", "/opt/homebrew/bin/gs",
                "/snap/bin/gs", "/opt/local/bin/gs", "/usr/pkg/bin/gs",
                "/usr/local/opt/ghostscript/bin/gs"
            }) {
                paths.add(Path.of(path));
            }
        }
        return paths;
    }
}

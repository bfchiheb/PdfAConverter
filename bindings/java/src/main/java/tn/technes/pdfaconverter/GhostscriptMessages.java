package tn.technes.pdfaconverter;

import java.util.ArrayList;
import java.util.List;

final class GhostscriptMessages {
    private static final String[] NOISE_MARKERS = {
        "GPL Ghostscript", "Copyright", "This software is supplied", "Loading Nimbus",
        "Loading Standard", "Can't find (or open)", "sfopen:", ">>showpage, press",
        "Operand stack:"
    };

    private GhostscriptMessages() {
    }

    static List<String> meaningfulLines(String stderr) {
        List<String> lines = new ArrayList<>();
        if (stderr == null) {
            return lines;
        }
        for (String rawLine : stderr.split("\\R")) {
            String line = rawLine.trim();
            if (line.isEmpty() || isNoise(line)) {
                continue;
            }
            lines.add(line);
        }
        return lines;
    }

    private static boolean isNoise(String line) {
        for (String marker : NOISE_MARKERS) {
            if (line.contains(marker)) {
                return true;
            }
        }
        return false;
    }
}

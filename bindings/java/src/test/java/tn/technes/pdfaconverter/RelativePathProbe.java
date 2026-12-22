package tn.technes.pdfaconverter;

import java.nio.file.Files;
import java.nio.file.Path;

/** Test helper launched in a child JVM to exercise relative output paths. */
public final class RelativePathProbe {
    private RelativePathProbe() {
    }

    public static void main(String[] args) throws Exception {
        Path input = Path.of(args[0]);
        Path output = Path.of(args[1]);
        try (OutputTransaction transaction = OutputTransaction.open(input, output)) {
            Files.write(transaction.stagedPath(), new byte[]{'%', 'P', 'D', 'F'});
            transaction.publish();
        }
    }
}

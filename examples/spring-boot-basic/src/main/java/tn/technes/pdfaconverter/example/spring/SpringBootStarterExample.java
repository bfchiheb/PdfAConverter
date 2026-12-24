package tn.technes.pdfaconverter.example.spring;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import tn.technes.pdfaconverter.ConversionResult;
import tn.technes.pdfaconverter.PdfAConverter;

import java.nio.file.Path;

/**
 * Runnable Spring Boot 4 example.
 *
 * <p>The starter auto-configures a {@link PdfAConverter} bean from
 * {@code application.properties}. Usage:
 * {@code SpringBootStarterExample <input.pdf> <output.pdf>}.
 */
@SpringBootApplication
public final class SpringBootStarterExample implements CommandLineRunner {

    private final PdfAConverter converter;

    /**
     * Creates the example with the auto-configured converter.
     *
     * @param converter converter bean configured by the starter
     */
    public SpringBootStarterExample(PdfAConverter converter) {
        this.converter = converter;
    }

    /**
     * Runs the example application.
     *
     * @param args input and output PDF paths
     */
    public static void main(String[] args) {
        SpringApplication.run(SpringBootStarterExample.class, args);
    }

    @Override
    public void run(String... args) {
        if (args.length != 2) {
            throw new IllegalArgumentException(
                "Usage: SpringBootStarterExample <input.pdf> <output.pdf>");
        }

        ConversionResult result = converter.convert(Path.of(args[0]), Path.of(args[1]));
        System.out.println("Converted: " + result.outputPath());
        for (String warning : result.warnings()) {
            System.out.println("Warning: " + warning);
        }
    }
}

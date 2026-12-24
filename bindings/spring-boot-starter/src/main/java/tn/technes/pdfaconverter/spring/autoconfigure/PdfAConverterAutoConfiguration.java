package tn.technes.pdfaconverter.spring.autoconfigure;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.ConfigurationPropertiesBinding;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.convert.converter.Converter;
import tn.technes.pdfaconverter.PdfAConverter;
import tn.technes.pdfaconverter.PdfALevel;

/**
 * Spring Boot auto-configuration for the PDF/A Converter library.
 *
 * <p>Creates a singleton {@link PdfAConverter} bean configured from
 * {@link PdfAProperties} unless the application already defines its own
 * converter bean. Spring closes the converter when the application context
 * shuts down via its {@code close()} method.
 */
@AutoConfiguration
@ConditionalOnClass(PdfAConverter.class)
@EnableConfigurationProperties(PdfAProperties.class)
public class PdfAConverterAutoConfiguration {

    /**
     * Creates the auto-configuration.
     */
    public PdfAConverterAutoConfiguration() {
    }

    /**
     * Creates the default converter bean if none is defined by the application.
     *
     * @param properties bound {@code pdfaconverter.*} configuration properties
     * @return a configured converter
     */
    @Bean
    @ConditionalOnMissingBean(PdfAConverter.class)
    public PdfAConverter pdfAConverter(PdfAProperties properties) {
        return PdfAConverter.builder()
            .level(properties.getLevel())
            .embedFonts(properties.isEmbedFonts())
            .compress(properties.isCompress())
            .downsampleImages(properties.isDownsampleImages())
            .imageDpi(properties.getImageDpi())
            .colorProfile(properties.getColorProfile())
            .title(properties.getTitle())
            .author(properties.getAuthor())
            .subject(properties.getSubject())
            .creator(properties.getCreator())
            .ghostscriptPath(properties.getGhostscriptPath())
            .build();
    }

    /**
     * Registers the PDF/A level converter used for relaxed property binding.
     *
     * @return converter from string values such as {@code 2b} to {@link PdfALevel}
     */
    @Bean
    @ConfigurationPropertiesBinding
    public Converter<String, PdfALevel> pdfALevelConverter() {
        return new PdfALevelConverter();
    }
}

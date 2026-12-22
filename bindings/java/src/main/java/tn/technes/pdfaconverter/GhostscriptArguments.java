package tn.technes.pdfaconverter;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

final class GhostscriptArguments {
    private GhostscriptArguments() {
    }

    static List<String> buildConvertCommand(Path ghostscript, Path input, Path output,
                                            Path prefix, PdfAOptions options, IccProfile icc) {
        List<String> args = new ArrayList<>();
        args.add(ghostscript.toString());
        args.add("-dNOPAUSE");
        args.add("-dBATCH");
        args.add("-dSAFER");
        args.add("--permit-file-read=" + icc.path.toAbsolutePath().normalize());
        args.add("-sDEVICE=pdfwrite");
        args.add("-sOutputFile=" + output.toAbsolutePath().normalize());
        args.add("-dPDFA=" + pdfaCode(options.level));
        args.add("-sColorConversionStrategy=" + icc.colorSpace.conversionStrategy);
        args.add("-dPDFACompatibilityPolicy=1");

        args.add(options.embedFonts ? "-dEmbedAllFonts=true" : "-dEmbedAllFonts=false");
        if (options.compress) {
            args.add("-dCompressPages=true");
            args.add("-dAutoFilterColorImages=true");
            args.add("-dAutoFilterGrayImages=true");
            args.add("-dAutoFilterMonoImages=true");
        } else {
            args.add("-dCompressPages=false");
            args.add("-dAutoFilterColorImages=false");
            args.add("-dAutoFilterGrayImages=false");
            args.add("-dAutoFilterMonoImages=false");
        }

        if (options.downsampleImages) {
            args.add("-dDownsampleColorImages=true");
            args.add("-dDownsampleGrayImages=true");
            args.add("-dDownsampleMonoImages=true");
            args.add("-dColorImageDownsampleType=/Bicubic");
            args.add("-dGrayImageDownsampleType=/Bicubic");
            args.add("-dMonoImageDownsampleType=/Subsample");
            args.add("-dColorImageResolution=" + options.imageDpi);
            args.add("-dGrayImageResolution=" + options.imageDpi);
            args.add("-dMonoImageResolution=" + options.imageDpi);
        } else {
            args.add("-dDownsampleColorImages=false");
            args.add("-dDownsampleGrayImages=false");
            args.add("-dDownsampleMonoImages=false");
        }

        args.add(prefix.toAbsolutePath().normalize().toString());
        args.add(input.toAbsolutePath().normalize().toString());

        String docInfo = buildDocInfoPdfmark(options);
        if (docInfo != null) {
            args.add("-c");
            args.add(docInfo);
        }
        return args;
    }

    static String buildPdfaPrefix(IccProfile profile) {
        String iccPath = escapePsString(profile.path.toAbsolutePath().normalize().toString());
        String identifier = pdfmarkString(profile.outputConditionIdentifier);
        return "%!\n"
            + "/ICCProfile (" + iccPath + ") def\n"
            + "[/_objdef {icc_PDFA} /type /stream /OBJ pdfmark\n"
            + "[{icc_PDFA} << /N " + profile.colorSpace.components + " >> /PUT pdfmark\n"
            + "[{icc_PDFA} ICCProfile (r) file /PUT pdfmark\n"
            + "[/_objdef {OutputIntent_PDFA} /type /dict /OBJ pdfmark\n"
            + "[{OutputIntent_PDFA} << /Type /OutputIntent /S /GTS_PDFA1 "
            + "/DestOutputProfile {icc_PDFA} /OutputConditionIdentifier " + identifier
            + " >> /PUT pdfmark\n"
            + "[{Catalog} << /OutputIntents [ {OutputIntent_PDFA} ] >> /PUT pdfmark\n";
    }

    static String buildDocInfoPdfmark(PdfAOptions options) {
        List<String> entries = new ArrayList<>();
        addEntry(entries, "/Title", options.title);
        addEntry(entries, "/Author", options.author);
        addEntry(entries, "/Subject", options.subject);
        addEntry(entries, "/Creator", options.creator);
        if (entries.isEmpty()) {
            return null;
        }
        return "[ " + String.join(" ", entries) + " /DOCINFO pdfmark";
    }

    private static void addEntry(List<String> entries, String key, String value) {
        if (value != null) {
            entries.add(key + " " + pdfmarkString(value));
        }
    }

    private static String pdfaCode(PdfALevel level) {
        switch (level) {
            case PDFA_1B:
                return "1";
            case PDFA_2B:
                return "2";
            case PDFA_3B:
                return "3";
            default:
                throw new IllegalArgumentException("Unsupported PDF/A level: " + level);
        }
    }

    private static String escapePsString(String value) {
        StringBuilder escaped = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '\\':
                    escaped.append("\\\\");
                    break;
                case '(':
                    escaped.append("\\(");
                    break;
                case ')':
                    escaped.append("\\)");
                    break;
                case '\r':
                case '\n':
                    escaped.append(' ');
                    break;
                default:
                    escaped.append(ch);
                    break;
            }
        }
        return escaped.toString();
    }

    private static String pdfmarkString(String value) {
        boolean ascii = true;
        for (int i = 0; i < value.length(); i++) {
            if (value.charAt(i) > 0x7f) {
                ascii = false;
                break;
            }
        }
        if (ascii) {
            return "(" + escapePsString(value) + ")";
        }
        StringBuilder hex = new StringBuilder("<FEFF");
        for (int i = 0; i < value.length(); i++) {
            hex.append(String.format("%04X", (int) value.charAt(i)));
        }
        return hex.append('>').toString();
    }
}

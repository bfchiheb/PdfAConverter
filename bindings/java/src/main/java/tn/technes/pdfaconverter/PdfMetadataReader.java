package tn.technes.pdfaconverter;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSBase;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.cos.COSString;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.common.PDMetadata;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.Calendar;

final class PdfMetadataReader {
    private static final String DC_NAMESPACE = "http://purl.org/dc/elements/1.1/";
    private static final String RDF_NAMESPACE = "http://www.w3.org/1999/02/22-rdf-syntax-ns#";
    private static final String PDFAID_NAMESPACE = "http://www.aiim.org/pdfa/ns/id/";

    private PdfMetadataReader() {
    }

    static InfoResult read(Path input) {
        try (PDDocument document = Loader.loadPDF(input.toFile())) {
            PDDocumentInformation information = document.getDocumentInformation();
            XmpMetadata xmp = readXmp(document);

            String title = firstNonBlank(text(information.getTitle()), xmp.title);
            String author = firstNonBlank(text(information.getAuthor()), xmp.author);
            String subject = firstNonBlank(text(information.getSubject()), xmp.subject);
            String creator = text(information.getCreator());
            String producer = text(information.getProducer());
            String creationDate = creationDate(information);

            return new InfoResult(
                document.getNumberOfPages(),
                title,
                author,
                subject,
                creator,
                producer,
                creationDate,
                document.isEncrypted(),
                xmp.pdfALevel
            );
        } catch (InvalidPasswordException e) {
            return new InfoResult(-1, null, null, null, null, null, null, Boolean.TRUE, null);
        } catch (IOException e) {
            throw new PdfAException(PdfAErrorCode.INVALID_PDF,
                "Failed to read PDF information from " + input + ": " + e.getMessage(), e);
        }
    }

    private static String creationDate(PDDocumentInformation information) {
        COSBase raw = information.getCOSObject().getDictionaryObject(COSName.CREATION_DATE);
        if (raw instanceof COSString) {
            String value = text(((COSString) raw).getString());
            if (value != null) {
                return value;
            }
        }
        Calendar calendar = information.getCreationDate();
        return calendar == null ? null : calendar.getTime().toString();
    }

    private static XmpMetadata readXmp(PDDocument document) {
        PDMetadata metadata = document.getDocumentCatalog().getMetadata();
        if (metadata == null) {
            return XmpMetadata.EMPTY;
        }
        try (InputStream stream = metadata.exportXMPMetadata()) {
            Document xml = parseXml(stream);
            return new XmpMetadata(
                xmpText(xml, "title"),
                xmpText(xml, "creator"),
                xmpText(xml, "description"),
                xmpPdfALevel(xml)
            );
        } catch (IOException | SAXException | ParserConfigurationException | RuntimeException e) {
            return XmpMetadata.EMPTY;
        }
    }

    private static Document parseXml(InputStream stream)
        throws ParserConfigurationException, IOException, SAXException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        DocumentBuilder builder = factory.newDocumentBuilder();
        return builder.parse(stream);
    }

    private static String xmpText(Document xml, String localName) {
        NodeList nodes = xml.getElementsByTagNameNS(DC_NAMESPACE, localName);
        for (int i = 0; i < nodes.getLength(); i++) {
            Node node = nodes.item(i);
            if (!(node instanceof Element)) {
                continue;
            }
            Element element = (Element) node;
            NodeList items = element.getElementsByTagNameNS(RDF_NAMESPACE, "li");
            if (items.getLength() > 0) {
                for (int j = 0; j < items.getLength(); j++) {
                    String value = text(items.item(j).getTextContent());
                    if (value != null) {
                        return value;
                    }
                }
            }
            String value = text(element.getTextContent());
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static PdfALevel xmpPdfALevel(Document xml) {
        NodeList elements = xml.getElementsByTagName("*");
        for (int i = 0; i < elements.getLength(); i++) {
            Node node = elements.item(i);
            if (!(node instanceof Element)) {
                continue;
            }
            Element element = (Element) node;
            String part = element.getAttributeNS(PDFAID_NAMESPACE, "part");
            String conformance = element.getAttributeNS(PDFAID_NAMESPACE, "conformance");
            if (part.isEmpty()) {
                part = childText(element, "part");
            }
            if (conformance.isEmpty()) {
                conformance = childText(element, "conformance");
            }
            if (!part.isEmpty() && !conformance.isEmpty()) {
                PdfALevel level = PdfALevel.fromPdfAId(part, conformance);
                if (level != null) {
                    return level;
                }
            }
        }
        return null;
    }

    private static String childText(Element parent, String localName) {
        NodeList children = parent.getElementsByTagNameNS(PDFAID_NAMESPACE, localName);
        if (children.getLength() == 0) {
            return "";
        }
        String value = text(children.item(0).getTextContent());
        return value == null ? "" : value;
    }

    private static String firstNonBlank(String primary, String fallback) {
        return primary != null ? primary : fallback;
    }

    private static String text(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static final class XmpMetadata {
        static final XmpMetadata EMPTY = new XmpMetadata(null, null, null, null);

        final String title;
        final String author;
        final String subject;
        final PdfALevel pdfALevel;

        XmpMetadata(String title, String author, String subject, PdfALevel pdfALevel) {
            this.title = title;
            this.author = author;
            this.subject = subject;
            this.pdfALevel = pdfALevel;
        }
    }
}

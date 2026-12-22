package tn.technes.pdfaconverter;

import java.util.Objects;

/**
 * Metadata returned for a PDF file.
 */
public final class InfoResult {
    private final int pages;
    private final String title;
    private final String author;
    private final String subject;
    private final String creator;
    private final String producer;
    private final String creationDate;
    private final Boolean encrypted;
    private final PdfALevel pdfALevel;

    InfoResult(int pages, String title, String author, String subject, String creator,
               String producer, String creationDate, Boolean encrypted,
               PdfALevel pdfALevel) {
        this.pages = pages;
        this.title = title;
        this.author = author;
        this.subject = subject;
        this.creator = creator;
        this.producer = producer;
        this.creationDate = creationDate;
        this.encrypted = encrypted;
        this.pdfALevel = pdfALevel;
    }

    /**
     * Returns the number of pages.
     *
     * @return page count, or {@code -1} if it could not be determined
     */
    public int pages() {
        return pages;
    }

    /**
     * Returns the document title.
     *
     * @return title, or {@code null} if unavailable
     */
    public String title() {
        return title;
    }

    /**
     * Returns the document author.
     *
     * @return author, or {@code null} if unavailable
     */
    public String author() {
        return author;
    }

    /**
     * Returns the document subject.
     *
     * @return subject, or {@code null} if unavailable
     */
    public String subject() {
        return subject;
    }

    /**
     * Returns the application that created the document.
     *
     * @return creator, or {@code null} if unavailable
     */
    public String creator() {
        return creator;
    }

    /**
     * Returns the producer of the PDF file.
     *
     * @return producer, or {@code null} if unavailable
     */
    public String producer() {
        return producer;
    }

    /**
     * Returns the document creation date string.
     *
     * @return creation date, or {@code null} if unavailable
     */
    public String creationDate() {
        return creationDate;
    }

    /**
     * Returns whether the PDF is encrypted.
     *
     * @return {@code Boolean.TRUE}/{@code Boolean.FALSE}, or {@code null} if unknown
     */
    public Boolean isEncrypted() {
        return encrypted;
    }

    /**
     * Returns the PDF/A level declared by the document metadata.
     *
     * <p>This value is read from XMP metadata and does not certify conformance.
     *
     * @return declared PDF/A level, or {@code null} if unknown
     */
    public PdfALevel pdfALevel() {
        return pdfALevel;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        InfoResult that = (InfoResult) o;
        return pages == that.pages
            && Objects.equals(title, that.title)
            && Objects.equals(author, that.author)
            && Objects.equals(subject, that.subject)
            && Objects.equals(creator, that.creator)
            && Objects.equals(producer, that.producer)
            && Objects.equals(creationDate, that.creationDate)
            && Objects.equals(encrypted, that.encrypted)
            && pdfALevel == that.pdfALevel;
    }

    @Override
    public int hashCode() {
        return Objects.hash(pages, title, author, subject, creator, producer,
            creationDate, encrypted, pdfALevel);
    }

    @Override
    public String toString() {
        return "InfoResult[pages=" + pages
            + ", title=" + title
            + ", author=" + author
            + ", subject=" + subject
            + ", creator=" + creator
            + ", producer=" + producer
            + ", creationDate=" + creationDate
            + ", isEncrypted=" + encrypted
            + ", pdfALevel=" + pdfALevel + "]";
    }
}

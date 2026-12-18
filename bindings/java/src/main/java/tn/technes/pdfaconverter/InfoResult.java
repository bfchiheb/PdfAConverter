package tn.technes.pdfaconverter;

import java.util.Objects;

/**
 * Basic metadata returned for a PDF file.
 */
public final class InfoResult {
    private final int pages;
    private final String title;
    private final String author;

    InfoResult(int pages, String title, String author) {
        this.pages = pages;
        this.title = title;
        this.author = author;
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

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        InfoResult that = (InfoResult) o;
        return pages == that.pages
            && Objects.equals(title, that.title)
            && Objects.equals(author, that.author);
    }

    @Override
    public int hashCode() {
        return Objects.hash(pages, title, author);
    }

    @Override
    public String toString() {
        return "InfoResult[pages=" + pages
            + ", title=" + title
            + ", author=" + author + "]";
    }
}

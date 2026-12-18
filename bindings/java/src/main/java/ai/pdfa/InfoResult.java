package ai.pdfa;

import java.util.Objects;

public final class InfoResult {
    private final int pages;
    private final String title;
    private final String author;
    private final String errorMessage;

    public InfoResult(int pages, String title, String author, String errorMessage) {
        this.pages = pages;
        this.title = title;
        this.author = author;
        this.errorMessage = errorMessage;
    }

    public int pages() {
        return pages;
    }

    public String title() {
        return title;
    }

    public String author() {
        return author;
    }

    public String errorMessage() {
        return errorMessage;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        InfoResult that = (InfoResult) o;
        return pages == that.pages
            && Objects.equals(title, that.title)
            && Objects.equals(author, that.author)
            && Objects.equals(errorMessage, that.errorMessage);
    }

    @Override
    public int hashCode() {
        return Objects.hash(pages, title, author, errorMessage);
    }

    @Override
    public String toString() {
        return "InfoResult[pages=" + pages
            + ", title=" + title
            + ", author=" + author
            + ", errorMessage=" + errorMessage + "]";
    }
}

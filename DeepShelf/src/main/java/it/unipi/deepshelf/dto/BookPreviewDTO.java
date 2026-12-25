package it.unipi.deepshelf.dto;

import it.unipi.deepshelf.model.mongodb.Book;

public record BookPreviewDTO(
        String bookId,
        String title,
        String coverImage,
        String author,
        Integer publishYear,
        double rating,
        int numRating) {

    public static BookPreviewDTO fromBook(Book book) {
        return new BookPreviewDTO(book.getBookId(), book.getTitle(), book.getCoverImage(),
                book.getAuthor().getFullName(), book.getPublishYear(), book.getRating(), book.getNumRating());
    }
}

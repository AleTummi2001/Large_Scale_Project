package it.unipi.deepshelf.dto;

import java.util.List;

import it.unipi.deepshelf.model.mongodb.Book;
import it.unipi.deepshelf.model.mongodb.BookAuthor;

public record BookDetailsDTO(
        String bookId,
        String title,
        String coverImage,
        BookAuthor author,
        List<String> genres,
        Integer publishYear,
        double rating,
        int numRating,
        long shelfInstance,
        String description,
        String language,
        List<String> characters,
        Integer pages,
        String publisher,
        List<String> awards,
        List<String> settings,
        Double price,
        List<String> penciler,
        List<String> coverArtist,
        List<String> editor,
        List<String> colourist,
        List<String> series) {

    public static BookDetailsDTO fromBook(Book book) {
        return new BookDetailsDTO(book.getBookId(), book.getTitle(), book.getCoverImage(), book.getAuthor(),
                book.getGenres(), book.getPublishYear(), book.getRating(), book.getNumRating(),
                book.getShelfInstance(), book.getDescription(), book.getLanguage(), book.getCharacters(),
                book.getPages(), book.getPublisher(), book.getAwards(), book.getSettings(), book.getPrice(),
                book.getPenciler(), book.getCoverArtist(), book.getEditor(), book.getColourist(), book.getSeries());
    }
}

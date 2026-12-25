package it.unipi.deepshelf.dto;

import it.unipi.deepshelf.model.mongodb.Book;

public enum BookType {
    ALL(null),
    BOOKS(Book.TYPE_BOOKS),
    COMICS(Book.TYPE_COMICS);

    private final String genre;

    BookType(String genre) {
        this.genre = genre;
    }

    /** Etichetta da cercare in genres, null per ALL. */
    public String getGenre() {
        return genre;
    }
}

package it.unipi.deepshelf.dto;

import io.swagger.v3.oas.annotations.Parameter;

public record BookSearchRequest(
        @Parameter(description = "Parole del titolo, anche solo l'inizio: hunger games")
        String title,
        @Parameter(description = "Parole del nome dell'autore, anche solo l'inizio")
        String author,
        @Parameter(description = "Nome esatto del genere, per esempio Fantasy")
        String genre,
        @Parameter(description = "Se manca vale ALL")
        BookType type,
        Integer yearFrom,
        Integer yearTo,
        @Parameter(description = "Nome esatto del disegnatore, solo per i fumetti")
        String penciler,
        @Parameter(description = "Nome esatto dell'autore della copertina, solo per i fumetti")
        String coverArtist,
        @Parameter(description = "Se manca vale TITLE")
        BookSort sort,
        @Parameter(description = "Libri da saltare: 20 per il primo show more, poi 40, 60...")
        Integer offset) {

    public BookSearchRequest {
        title = emptyToNull(title);
        author = emptyToNull(author);
        genre = emptyToNull(genre);
        penciler = emptyToNull(penciler);
        coverArtist = emptyToNull(coverArtist);
        type = type == null ? BookType.ALL : type;
        sort = sort == null ? BookSort.TITLE : sort;
        offset = offset == null ? 0 : offset;
    }

    private static String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}

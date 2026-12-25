package it.unipi.deepshelf.dto;

public record BookSearchRequest(
        String title,
        String author,
        String genre,
        BookType type,
        Integer yearFrom,
        Integer yearTo,
        String penciler,
        String coverArtist,
        BookSort sort,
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

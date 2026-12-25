package it.unipi.deepshelf.service;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import it.unipi.deepshelf.dto.BookPreviewDTO;
import it.unipi.deepshelf.dto.BookSearchRequest;
import it.unipi.deepshelf.dto.BookSearchResult;
import it.unipi.deepshelf.dto.BookType;
import it.unipi.deepshelf.model.mongodb.Book;
import it.unipi.deepshelf.repository.mongodb.BookSearchRepository;
import it.unipi.deepshelf.util.SearchWords;
import org.springframework.stereotype.Service;

@Service
public class BookSearchService {

    public static final int PAGE_SIZE = 20;

    private final BookSearchRepository bookSearchRepository;

    public BookSearchService(BookSearchRepository bookSearchRepository) {
        this.bookSearchRepository = bookSearchRepository;
    }

    public BookSearchResult search(BookSearchRequest request) {
        validate(request);

        List<Book> found = bookSearchRepository.search(request, PAGE_SIZE + 1);
        List<BookPreviewDTO> books = found.stream()
                .limit(PAGE_SIZE)
                .map(BookPreviewDTO::fromBook)
                .toList();
        return new BookSearchResult(books, found.size() > PAGE_SIZE);
    }

    private void validate(BookSearchRequest request) {
        boolean onlyType = Stream.of(request.title(), request.author(), request.genre(), request.yearFrom(),
                request.yearTo(), request.penciler(), request.coverArtist()).allMatch(Objects::isNull);
        if (onlyType) {
            throw new InvalidSearchException("Compila almeno un campo oltre al tipo");
        }
        if (hasNoWords(request.title()) || hasNoWords(request.author())) {
            throw new InvalidSearchException("Titolo e autore devono contenere almeno una lettera o un numero");
        }
        if (Book.TYPE_BOOKS.equals(request.genre()) || Book.TYPE_COMICS.equals(request.genre())) {
            throw new InvalidSearchException("Books e Comics si scelgono con il tipo, non con il genere");
        }
        if (request.type() == BookType.BOOKS && (request.penciler() != null || request.coverArtist() != null)) {
            throw new InvalidSearchException("Penciler e cover artist esistono solo per i fumetti");
        }
        if (request.yearFrom() != null && request.yearTo() != null && request.yearFrom() > request.yearTo()) {
            throw new InvalidSearchException("L'anno iniziale supera quello finale");
        }
        if (request.offset() < 0) {
            throw new InvalidSearchException("L'offset non può essere negativo");
        }
    }

    private boolean hasNoWords(String text) {
        return text != null && SearchWords.of(text).isEmpty();
    }
}

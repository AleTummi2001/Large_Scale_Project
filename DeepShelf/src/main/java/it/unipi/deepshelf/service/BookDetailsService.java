package it.unipi.deepshelf.service;

import it.unipi.deepshelf.dto.BookDetailsDTO;
import it.unipi.deepshelf.repository.mongodb.BookRepository;
import org.springframework.stereotype.Service;

@Service
public class BookDetailsService {

    private final BookRepository bookRepository;
    private final HistBookService histBookService;
    private final UserRatingService userRatingService;

    public BookDetailsService(BookRepository bookRepository, HistBookService histBookService,
                              UserRatingService userRatingService) {
        this.bookRepository = bookRepository;
        this.histBookService = histBookService;
        this.userRatingService = userRatingService;
    }

    public BookDetailsDTO getDetails(String bookId) {
        return bookRepository.findDetails(bookId)
                .map(BookDetailsDTO::fromBook)
                .orElseThrow(() -> new NotFoundException("Libro non trovato"));
    }

    /**
     * Il click su «more information» di un utente: apre la scheda, mette il libro in cima alla sua cronologia e,
     * se l'ha votato, aggiorna titolo e copertina copiati nel voto.
     */
    public BookDetailsDTO openDetails(String bookId, String username) {
        String validUsername = HistBookService.validUsername(username);
        BookDetailsDTO book = getDetails(bookId);
        histBookService.addVisit(validUsername, book);
        userRatingService.refreshBookCopy(validUsername, bookId, book.title(), book.coverImage());
        return book;
    }
}

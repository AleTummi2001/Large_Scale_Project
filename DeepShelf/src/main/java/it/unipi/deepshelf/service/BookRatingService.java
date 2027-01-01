package it.unipi.deepshelf.service;

import java.util.Optional;

import it.unipi.deepshelf.dto.BookRatingDTO;
import it.unipi.deepshelf.model.mongodb.Book;
import it.unipi.deepshelf.model.mongodb.SyncTarget;
import it.unipi.deepshelf.repository.mongodb.BookRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

/** Q24: prima il voto nell'utente, poi media e numero dei voti nel libro. */
@Service
public class BookRatingService {

    private static final Logger log = LoggerFactory.getLogger(BookRatingService.class);
    private static final String OPERATION = "UPDATE_RATING";

    private final UserRatingService userRatingService;
    private final BookRepository bookRepository;
    private final SyncLogService syncLogService;

    public BookRatingService(UserRatingService userRatingService, BookRepository bookRepository,
                             SyncLogService syncLogService) {
        this.userRatingService = userRatingService;
        this.bookRepository = bookRepository;
        this.syncLogService = syncLogService;
    }

    public BookRatingDTO addRating(String username, String bookId, int rating) {
        Book book = bookRepository.findTitleAndCover(bookId)
                .orElseThrow(() -> new NotFoundException("Libro non trovato"));
        userRatingService.addRating(username, bookId, rating, book.getTitle(), book.getCoverImage());
        return updateBook(bookId, rating, rating, 1);
    }

    public BookRatingDTO changeRating(String username, String bookId, int newRating) {
        int oldRating = userRatingService.changeRating(username, bookId, newRating);
        return updateBook(bookId, newRating, newRating - oldRating, 0);
    }

    public BookRatingDTO removeRating(String username, String bookId) {
        int oldRating = userRatingService.removeRating(username, bookId);
        return updateBook(bookId, null, -oldRating, -1);
    }

    private BookRatingDTO updateBook(String bookId, Integer userRating, int sumDelta, int countDelta) {
        Optional<Book> book = Optional.empty();
        try {
            book = bookRepository.updateRating(bookId, sumDelta, countDelta);
        } catch (DataAccessException exception) {
            log.warn("Media non aggiornata per il libro {}: {}", bookId, exception.getMessage());
            enqueue(bookId, sumDelta, countDelta);
        }
        return new BookRatingDTO(bookId, userRating,
                book.map(Book::getRating).orElse(null), book.map(Book::getNumRating).orElse(null));
    }

    /** Le variazioni si sommano nell'evento in attesa (C5). Il conteggio va per primo: vedi docs/voti-libri.md. */
    private void enqueue(String bookId, int sumDelta, int countDelta) {
        try {
            if (countDelta != 0) {
                syncLogService.enqueueDelta(SyncTarget.MONGO_BOOK_RATING, bookId, OPERATION, "countDelta", countDelta);
            }
            if (sumDelta != 0) {
                syncLogService.enqueueDelta(SyncTarget.MONGO_BOOK_RATING, bookId, OPERATION, "sumDelta", sumDelta);
            }
        } catch (DataAccessException exception) {
            log.error("Evento MONGO_BOOK_RATING non registrato per il libro {} (somma {}, conteggio {}): {}",
                    bookId, sumDelta, countDelta, exception.getMessage());
        }
    }
}

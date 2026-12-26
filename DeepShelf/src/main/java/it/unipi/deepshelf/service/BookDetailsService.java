package it.unipi.deepshelf.service;

import it.unipi.deepshelf.dto.BookDetailsDTO;
import it.unipi.deepshelf.repository.mongodb.BookRepository;
import org.springframework.stereotype.Service;

@Service
public class BookDetailsService {

    private final BookRepository bookRepository;
    private final HistBookService histBookService;

    public BookDetailsService(BookRepository bookRepository, HistBookService histBookService) {
        this.bookRepository = bookRepository;
        this.histBookService = histBookService;
    }

    public BookDetailsDTO getDetails(String bookId) {
        return bookRepository.findDetails(bookId)
                .map(BookDetailsDTO::fromBook)
                .orElseThrow(() -> new NotFoundException("Libro non trovato"));
    }

    /** Il click su «more information» di un utente: apre la scheda e mette il libro in cima alla sua cronologia. */
    public BookDetailsDTO openDetails(String bookId, String username) {
        String validUsername = HistBookService.validUsername(username);
        BookDetailsDTO book = getDetails(bookId);
        histBookService.addVisit(validUsername, book);
        return book;
    }
}

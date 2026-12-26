package it.unipi.deepshelf.service;

import it.unipi.deepshelf.dto.BookDetailsDTO;
import it.unipi.deepshelf.repository.mongodb.BookRepository;
import org.springframework.stereotype.Service;

@Service
public class BookDetailsService {

    private final BookRepository bookRepository;

    public BookDetailsService(BookRepository bookRepository) {
        this.bookRepository = bookRepository;
    }

    public BookDetailsDTO getDetails(String bookId) {
        return bookRepository.findDetails(bookId)
                .map(BookDetailsDTO::fromBook)
                .orElseThrow(() -> new NotFoundException("Libro non trovato"));
    }
}

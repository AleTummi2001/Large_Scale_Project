package it.unipi.deepshelf.service;

import java.util.List;
import java.util.Locale;

import it.unipi.deepshelf.dto.BookDetailsDTO;
import it.unipi.deepshelf.model.redis.HistBookEntry;
import it.unipi.deepshelf.repository.redis.HistBookRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

@Service
public class HistBookService {

    private static final Logger log = LoggerFactory.getLogger(HistBookService.class);

    private final HistBookRepository histBookRepository;

    public HistBookService(HistBookRepository histBookRepository) {
        this.histBookRepository = histBookRepository;
    }

    /** Se Redis non risponde la visita non viene salvata, ma la scheda del libro si apre lo stesso. */
    public void addVisit(String username, BookDetailsDTO book) {
        try {
            histBookRepository.save(username,
                    new HistBookEntry(book.bookId(), book.title(), book.coverImage()), System.currentTimeMillis());
        } catch (DataAccessException exception) {
            log.warn("Visita non salvata nella cronologia: {}", exception.getMessage());
        }
    }

    public List<HistBookEntry> getHistBook(String username) {
        String validUsername = validUsername(username);
        try {
            return histBookRepository.findAll(validUsername);
        } catch (DataAccessException exception) {
            log.warn("Cronologia non letta: {}", exception.getMessage());
            throw new HistBookUnavailableException();
        }
    }

    /** Lo username entra nel nome della chiave: minuscolo, senza due punti né graffe. */
    public static String validUsername(String username) {
        if (username.isBlank() || username.matches(".*[:{}\\s].*")) {
            throw new InvalidUsernameException();
        }
        return username.toLowerCase(Locale.ROOT);
    }
}

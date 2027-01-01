package it.unipi.deepshelf.service;

import java.util.Locale;

import it.unipi.deepshelf.model.mongodb.UserRating;
import it.unipi.deepshelf.repository.mongodb.UserRatingRepository;
import it.unipi.deepshelf.repository.mongodb.UserRepository;
import org.bson.types.ObjectId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

/**
 * Voti nel documento utente (M3). Pensato per essere chiamato dal codice dei voti di Alessandro, che poi aggiorna
 * la media del libro con le formule incrementali: change e remove restituiscono il vecchio voto, che serve a quello.
 */
@Service
public class UserRatingService {

    private static final Logger log = LoggerFactory.getLogger(UserRatingService.class);

    public static final int MIN_RATING = 1;
    public static final int MAX_RATING = 10;

    private final UserRatingRepository userRatingRepository;
    private final UserRepository userRepository;

    public UserRatingService(UserRatingRepository userRatingRepository, UserRepository userRepository) {
        this.userRatingRepository = userRatingRepository;
        this.userRepository = userRepository;
    }

    /** Nuovo voto. Titolo e copertina sono copie del libro, per mostrare i voti senza leggere i libri. */
    public void addRating(String username, String bookId, int rating, String title, String coverImage) {
        checkRating(rating);
        checkBookId(bookId);
        String name = normalize(username);
        if (!userRepository.existsByUsername(name)) {
            throw new NotFoundException("Utente non trovato");
        }
        if (!userRatingRepository.addRating(name, new UserRating(bookId, rating, title, coverImage))) {
            throw new InvalidDataException("Questo libro è già stato votato: si può modificare o togliere il voto");
        }
    }

    /** Cambia il voto e restituisce il vecchio valore. */
    public int changeRating(String username, String bookId, int newRating) {
        checkRating(newRating);
        checkBookId(bookId);
        return userRatingRepository.changeRating(normalize(username), new ObjectId(bookId), newRating)
                .orElseThrow(() -> new NotFoundException("Voto non trovato"));
    }

    /** Toglie il voto e restituisce il vecchio valore. */
    public int removeRating(String username, String bookId) {
        checkBookId(bookId);
        return userRatingRepository.removeRating(normalize(username), new ObjectId(bookId))
                .orElseThrow(() -> new NotFoundException("Voto non trovato"));
    }

    /** Il libro è già stato letto da chi chiama. Se la scrittura fallisce, la copia si aggiorna alla prossima apertura. */
    public void refreshBookCopy(String username, String bookId, String title, String coverImage) {
        try {
            userRatingRepository.refreshBookCopy(normalize(username), new ObjectId(bookId), title, coverImage);
        } catch (DataAccessException exception) {
            log.warn("Copia nel voto non aggiornata per il libro {}: {}", bookId, exception.getMessage());
        }
    }

    private static void checkRating(int rating) {
        if (rating < MIN_RATING || rating > MAX_RATING) {
            throw new InvalidDataException("Il voto deve essere un intero da " + MIN_RATING + " a " + MAX_RATING);
        }
    }

    private static void checkBookId(String bookId) {
        if (bookId == null || !ObjectId.isValid(bookId)) {
            throw new InvalidDataException("Id del libro non valido");
        }
    }

    private static String normalize(String username) {
        return username.strip().toLowerCase(Locale.ROOT);
    }
}

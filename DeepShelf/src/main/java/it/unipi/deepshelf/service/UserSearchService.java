package it.unipi.deepshelf.service;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import it.unipi.deepshelf.dto.UserSearchItemDTO;
import it.unipi.deepshelf.model.mongodb.User;
import it.unipi.deepshelf.repository.mongodb.UserRepository;
import it.unipi.deepshelf.repository.mongodb.UserSearchRepository;
import it.unipi.deepshelf.util.SearchWords;
import org.springframework.stereotype.Service;

/**
 * Ricerca utenti (Q7). Se il testo comincia con «@» si cerca per username, altrimenti per le parole del nome.
 * Tutto da MongoDB. Se si indica chi cerca, i suoi amici sono segnalati e lui non compare tra i risultati.
 */
@Service
public class UserSearchService {

    public static final int MAX_RESULTS = 20;
    private static final Pattern USERNAME_PREFIX = Pattern.compile("^[a-z0-9._-]+$");

    private final UserSearchRepository userSearchRepository;
    private final UserRepository userRepository;

    public UserSearchService(UserSearchRepository userSearchRepository, UserRepository userRepository) {
        this.userSearchRepository = userSearchRepository;
        this.userRepository = userRepository;
    }

    public List<UserSearchItemDTO> search(String text, String requester) {
        if (text == null || text.isBlank()) {
            throw new InvalidDataException("Scrivi un nome e cognome, oppure @ e l'inizio di uno username");
        }
        String searcher = requester == null || requester.isBlank() ? null : requester.strip().toLowerCase(Locale.ROOT);
        Set<String> friends = searcher == null ? Set.of() : Set.copyOf(userRepository.findFriends(searcher)
                .orElseThrow(() -> new NotFoundException("Utente non trovato")));

        List<User> found = text.strip().startsWith("@")
                ? searchByUsername(text.strip().substring(1).toLowerCase(Locale.ROOT), searcher)
                : searchByName(text, searcher);
        return found.stream()
                .map(user -> new UserSearchItemDTO(user.getUsername(), user.getFullName(),
                        friends.contains(user.getUsername())))
                .toList();
    }

    private List<User> searchByUsername(String prefix, String searcher) {
        if (!USERNAME_PREFIX.matcher(prefix).matches()) {
            throw new InvalidDataException("Dopo @ servono lettere, numeri, punto, trattino o trattino basso");
        }
        return userSearchRepository.searchByUsernamePrefix(prefix, searcher, MAX_RESULTS);
    }

    private List<User> searchByName(String text, String searcher) {
        List<String> words = SearchWords.of(text);
        if (words.isEmpty()) {
            throw new InvalidDataException("Il nome deve contenere almeno una lettera o un numero");
        }
        return userSearchRepository.searchByWords(words, searcher, MAX_RESULTS);
    }
}

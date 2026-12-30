package it.unipi.deepshelf.service;

import java.util.List;
import java.util.Locale;

import it.unipi.deepshelf.dto.RatingsResult;
import it.unipi.deepshelf.dto.UserPageDTO;
import it.unipi.deepshelf.model.mongodb.SharedBook;
import it.unipi.deepshelf.model.mongodb.UserPageView;
import it.unipi.deepshelf.model.mongodb.UserRating;
import it.unipi.deepshelf.repository.mongodb.UserPageRepository;
import org.springframework.stereotype.Service;

/** Pagina di un utente (Q3) e «show more» dei suoi ultimi votati (Q4): tutto da MongoDB. */
@Service
public class UserPageService {

    public static final int PAGE_SIZE = 20;

    private final UserPageRepository userPageRepository;

    public UserPageService(UserPageRepository userPageRepository) {
        this.userPageRepository = userPageRepository;
    }

    public UserPageDTO getPage(String username) {
        // Si chiede un voto in più per sapere se ce ne sono altri oltre ai 20 mostrati
        UserPageView view = userPageRepository.findPage(normalize(username), PAGE_SIZE + 1, PAGE_SIZE)
                .orElseThrow(() -> new NotFoundException("Utente non trovato"));
        List<UserRating> rated = view.lastRated() == null ? List.of() : view.lastRated();
        List<SharedBook> shared = view.lastShared() == null ? List.of() : view.lastShared();
        return new UserPageDTO(view.username(), view.fullName(), view.shelfCount(), view.friendsCount(),
                rated.stream().limit(PAGE_SIZE).toList(), rated.size() > PAGE_SIZE, shared);
    }

    /** {@code offset} = quanti voti sono già mostrati: 20 per il primo «show more», poi 40, 60... */
    public RatingsResult getRatings(String username, int offset) {
        if (offset < 0) {
            throw new InvalidOffsetException();
        }
        List<UserRating> found = userPageRepository.findRatings(normalize(username), offset, PAGE_SIZE + 1)
                .orElseThrow(() -> new NotFoundException("Utente non trovato"));
        return new RatingsResult(found.stream().limit(PAGE_SIZE).toList(), found.size() > PAGE_SIZE);
    }

    private static String normalize(String username) {
        return username.strip().toLowerCase(Locale.ROOT);
    }
}

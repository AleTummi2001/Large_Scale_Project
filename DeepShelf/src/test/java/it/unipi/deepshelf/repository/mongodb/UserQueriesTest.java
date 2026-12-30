package it.unipi.deepshelf.repository.mongodb;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import it.unipi.deepshelf.model.mongodb.BookAuthor;
import it.unipi.deepshelf.model.mongodb.SharedBook;
import it.unipi.deepshelf.model.mongodb.ShelfBook;
import it.unipi.deepshelf.model.mongodb.User;
import it.unipi.deepshelf.model.mongodb.UserPageView;
import it.unipi.deepshelf.model.mongodb.UserRating;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

/** Richiede MongoDB su localhost:27017. Usa il database deepshelf_test, non quello dell'applicazione. */
@DataMongoTest(properties = "spring.mongodb.uri=mongodb://localhost:27017/deepshelf_test")
@Import({UserPageRepository.class, UserSearchRepository.class, UserRepository.class})
class UserQueriesTest {

    @Autowired
    private MongoTemplate mongoTemplate;
    @Autowired
    private UserPageRepository pageRepository;
    @Autowired
    private UserSearchRepository searchRepository;
    @Autowired
    private UserRepository userRepository;

    @BeforeEach
    void emptyCollection() {
        mongoTemplate.remove(new Query(), User.class);
    }

    @Test
    void countsShelfAndFriendsAndReturnsTheNewestRatingsFirst() {
        User anna = user("anna", "Anna Verdi");
        anna.getFriends().addAll(List.of("luca", "lucia"));
        anna.getShelf().add(new ShelfBook(id(), "Dune", null, BookAuthor.unknown(), List.of("Books")));
        anna.getRatings().addAll(List.of(rating("Primo", 5), rating("Secondo", 7), rating("Terzo", 10)));
        anna.getLastShared().add(new SharedBook(id(), "Emma", "emma.jpg"));
        mongoTemplate.insert(anna);

        UserPageView page = pageRepository.findPage("anna", 2, 20).orElseThrow();

        assertThat(page.fullName()).isEqualTo("Anna Verdi");
        assertThat(page.shelfCount()).isEqualTo(1);
        assertThat(page.friendsCount()).isEqualTo(2);
        assertThat(page.lastRated()).extracting(UserRating::getTitle).containsExactly("Terzo", "Secondo");
        assertThat(page.lastShared()).extracting(SharedBook::getTitle).containsExactly("Emma");
    }

    @Test
    void readsAUserCreatedBeforeTheLastSharedField() {
        mongoTemplate.getCollection("users").insertOne(new Document("username", "vecchia")
                .append("fullName", "Utente Vecchio").append("shelf", List.of()).append("friends", List.of())
                .append("ratings", List.of()));

        UserPageView page = pageRepository.findPage("vecchia", 21, 20).orElseThrow();

        assertThat(page.shelfCount()).isZero();
        assertThat(page.lastShared()).isNullOrEmpty();
    }

    @Test
    void readsAUserInsertedByHandWithoutTheArrays() {
        mongoTemplate.getCollection("users").insertOne(new Document("username", "amano")
                .append("fullName", "Utente A Mano"));

        UserPageView page = pageRepository.findPage("amano", 21, 20).orElseThrow();

        assertThat(page.shelfCount()).isZero();
        assertThat(page.friendsCount()).isZero();
    }

    @Test
    void readsTheRatingsAPageAtATime() {
        User anna = user("anna", "Anna Verdi");
        for (int i = 1; i <= 5; i++) {
            anna.getRatings().add(rating("Libro " + i, i));
        }
        mongoTemplate.insert(anna);

        assertThat(pageRepository.findRatings("anna", 0, 2).orElseThrow())
                .extracting(UserRating::getTitle).containsExactly("Libro 5", "Libro 4");
        assertThat(pageRepository.findRatings("anna", 4, 2).orElseThrow())
                .extracting(UserRating::getTitle).containsExactly("Libro 1");
        assertThat(pageRepository.findRatings("anna", 10, 2).orElseThrow()).isEmpty();
        assertThat(pageRepository.findRatings("nessuno", 0, 2)).isEmpty();
        assertThat(pageRepository.findPage("nessuno", 21, 20)).isEmpty();
    }

    @Test
    void searchesTheUsernamePrefixAndExcludesWhoIsSearching() {
        mongoTemplate.insert(List.of(user("anna", "Anna Verdi"), user("annalisa", "Annalisa Neri"),
                user("bruno", "Bruno Gialli"), user("a.b", "Ada Bianchi"), user("axb", "Axel Bruni")), User.class);

        assertThat(names(searchRepository.searchByUsernamePrefix("ann", null, 20)))
                .containsExactly("anna", "annalisa");
        assertThat(names(searchRepository.searchByUsernamePrefix("ann", "anna", 20))).containsExactly("annalisa");
        assertThat(names(searchRepository.searchByUsernamePrefix("a.", null, 20))).containsExactly("a.b");
        assertThat(searchRepository.searchByUsernamePrefix("zzz", null, 20)).isEmpty();
    }

    @Test
    void searchesTheNameByBeginningOfTheWordsInAnyOrder() {
        mongoTemplate.insert(List.of(user("luca", "Luca Rossi"), user("lucia", "Lucia Rosso"),
                user("mario", "Mario Rossi")), User.class);

        assertThat(names(searchRepository.searchByWords(List.of("lu", "ro"), null, 20)))
                .containsExactly("luca", "lucia");
        assertThat(names(searchRepository.searchByWords(List.of("rossi", "luc"), null, 20))).containsExactly("luca");
        assertThat(names(searchRepository.searchByWords(List.of("rossi"), "mario", 20))).containsExactly("luca");
        assertThat(searchRepository.searchByWords(List.of("ossi"), null, 20)).isEmpty();
    }

    @Test
    void limitsTheNumberOfResults() {
        for (int i = 0; i < 25; i++) {
            mongoTemplate.insert(user("utente" + String.format("%02d", i), "Utente Prova " + i));
        }

        assertThat(searchRepository.searchByUsernamePrefix("utente", null, 20)).hasSize(20);
    }

    @Test
    void readsOnlyTheFriendsList() {
        User anna = user("anna", "Anna Verdi");
        anna.getFriends().add("luca");
        mongoTemplate.insert(anna);

        assertThat(userRepository.findFriends("anna")).contains(List.of("luca"));
        assertThat(userRepository.findFriends("nessuno")).isEmpty();
    }

    private static User user(String username, String fullName) {
        User user = new User();
        user.setUsername(username);
        user.setFullName(fullName);
        return user;
    }

    private static UserRating rating(String title, int value) {
        return new UserRating(id(), value, title, null);
    }

    private static String id() {
        return new ObjectId().toHexString();
    }

    private static List<String> names(List<User> users) {
        return users.stream().map(User::getUsername).toList();
    }
}

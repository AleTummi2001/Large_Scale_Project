package it.unipi.deepshelf.repository.mongodb;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import it.unipi.deepshelf.model.mongodb.User;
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
@Import({UserAccountRepository.class, UserRatingRepository.class})
class UserUpdatesTest {

    @Autowired
    private MongoTemplate mongoTemplate;
    @Autowired
    private UserAccountRepository accountRepository;
    @Autowired
    private UserRatingRepository ratingRepository;

    private final ObjectId dune = new ObjectId();
    private final ObjectId emma = new ObjectId();

    @BeforeEach
    void emptyCollection() {
        mongoTemplate.remove(new Query(), User.class);
        User anna = new User();
        anna.setUsername("anna");
        anna.setFullName("Anna Verdi");
        anna.setEmail("vecchia@example.com");
        anna.setBirthDate("1999-09-09");
        anna.setPasswordHash("hash-vecchio");
        mongoTemplate.insert(anna);
    }

    @Test
    void changesOnlyTheGivenFieldsAndReturnsTheUpdatedUser() {
        User updated = accountRepository.updateDetails("anna", null, "nuova@example.com").orElseThrow();

        assertThat(updated.getEmail()).isEqualTo("nuova@example.com");
        assertThat(updated.getBirthDate()).isEqualTo("1999-09-09");
        assertThat(updated.getFullName()).isEqualTo("Anna Verdi");
        assertThat(updated.getPasswordHash()).isNull();
        assertThat(accountRepository.updateDetails("anna", "2000-01-02", null).orElseThrow().getEmail())
                .isEqualTo("nuova@example.com");
        assertThat(accountRepository.updateDetails("nessuno", "2000-01-02", null)).isEmpty();
    }

    @Test
    void replacesThePasswordHashOnlyIfItIsStillTheOldOne() {
        assertThat(accountRepository.replacePasswordHash("anna", "altro-hash", "hash-nuovo")).isFalse();
        assertThat(accountRepository.replacePasswordHash("anna", "hash-vecchio", "hash-nuovo")).isTrue();
        assertThat(accountRepository.replacePasswordHash("anna", "hash-vecchio", "hash-ancora")).isFalse();
        assertThat(storedUser().getString("passwordHash")).isEqualTo("hash-nuovo");
    }

    @Test
    void addsAVoteOnlyOncePerBookAndStoresTheBookIdAsObjectId() {
        assertThat(ratingRepository.addRating("anna", rating(dune, 8, "Dune"))).isTrue();
        assertThat(ratingRepository.addRating("anna", rating(dune, 5, "Dune"))).isFalse();
        assertThat(ratingRepository.addRating("anna", rating(emma, 6, "Emma"))).isTrue();
        assertThat(ratingRepository.addRating("nessuno", rating(emma, 6, "Emma"))).isFalse();

        List<Document> stored = storedUser().getList("ratings", Document.class);
        assertThat(stored).extracting(vote -> vote.getString("title")).containsExactly("Dune", "Emma");
        assertThat(stored.getFirst().get("bookId")).isEqualTo(dune);
        assertThat(stored.getFirst().getInteger("rating")).isEqualTo(8);
    }

    @Test
    void changesAVoteAndReturnsTheOldOne() {
        ratingRepository.addRating("anna", rating(dune, 8, "Dune"));
        ratingRepository.addRating("anna", rating(emma, 6, "Emma"));

        assertThat(ratingRepository.changeRating("anna", dune, 3)).contains(8);
        assertThat(ratingRepository.changeRating("anna", new ObjectId(), 3)).isEmpty();
        assertThat(ratingRepository.changeRating("nessuno", dune, 3)).isEmpty();

        List<Document> stored = storedUser().getList("ratings", Document.class);
        assertThat(stored).extracting(vote -> vote.getInteger("rating")).containsExactly(3, 6);
    }

    @Test
    void removesAVoteAndReturnsTheOldOne() {
        ratingRepository.addRating("anna", rating(dune, 8, "Dune"));
        ratingRepository.addRating("anna", rating(emma, 6, "Emma"));

        assertThat(ratingRepository.removeRating("anna", dune)).contains(8);
        assertThat(ratingRepository.removeRating("anna", dune)).isEmpty();

        List<Document> stored = storedUser().getList("ratings", Document.class);
        assertThat(stored).extracting(vote -> vote.getString("title")).containsExactly("Emma");
    }

    private Document storedUser() {
        return mongoTemplate.getCollection("users").find().first();
    }

    private static UserRating rating(ObjectId bookId, int value, String title) {
        return new UserRating(bookId.toHexString(), value, title, null);
    }
}

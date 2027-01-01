package it.unipi.deepshelf.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;

import java.util.List;
import java.util.stream.IntStream;

import it.unipi.deepshelf.dto.BookRatingDTO;
import it.unipi.deepshelf.model.mongodb.Book;
import it.unipi.deepshelf.model.mongodb.BookAuthor;
import it.unipi.deepshelf.model.mongodb.SyncLog;
import it.unipi.deepshelf.model.mongodb.SyncTarget;
import it.unipi.deepshelf.model.mongodb.User;
import it.unipi.deepshelf.repository.mongodb.BookRepository;
import it.unipi.deepshelf.repository.mongodb.SyncLogAtomicRepository;
import it.unipi.deepshelf.repository.mongodb.UserRatingRepository;
import it.unipi.deepshelf.repository.mongodb.UserRepository;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** Richiede MongoDB su localhost:27017. Usa il database deepshelf_test, non quello dell'applicazione. */
@DataMongoTest(properties = "spring.mongodb.uri=mongodb://localhost:27017/deepshelf_test")
@Import({BookRatingService.class, UserRatingService.class, UserRatingRepository.class, SyncLogService.class,
        SyncLogAtomicRepository.class, BookRepository.class, UserRepository.class})
class BookRatingServiceTest {

    @Autowired
    private MongoTemplate mongoTemplate;
    @Autowired
    private BookRatingService service;
    @MockitoSpyBean
    private BookRepository bookRepository;
    @MockitoSpyBean
    private SyncLogService syncLogService;

    private String bookId;

    @BeforeEach
    void prepare() {
        mongoTemplate.remove(new Query(), Book.class);
        mongoTemplate.remove(new Query(), User.class);
        mongoTemplate.remove(new Query(), SyncLog.class);
        Book dune = new Book();
        dune.setTitle("Dune");
        dune.setCoverImage("dune.jpg");
        dune.setAuthor(BookAuthor.unknown());
        bookId = mongoTemplate.insert(dune).getBookId();
        for (String username : List.of("anna", "bruno", "carla")) {
            insertUser(username);
        }
    }

    @Test
    void updatesAverageAndCountWithTheThreeOperations() {
        assertRating(service.addRating("anna", bookId, 8), 8, 8.0, 1);
        assertRating(service.addRating("bruno", bookId, 5), 5, 6.5, 2);
        assertRating(service.addRating("carla", bookId, 10), 10, 23.0 / 3, 3);
        assertRating(service.changeRating("bruno", bookId, 9), 9, 9.0, 3);
        assertRating(service.removeRating("carla", bookId), null, 8.5, 2);
        assertRating(service.removeRating("anna", bookId), null, 9.0, 1);
        assertRating(service.removeRating("bruno", bookId), null, 0.0, 0);

        Book stored = mongoTemplate.findById(bookId, Book.class);
        assertThat(stored.getTitle()).isEqualTo("Dune");
        assertThat(stored.getRating()).isZero();
        assertThat(stored.getNumRating()).isZero();
        assertThat(mongoTemplate.count(new Query(), SyncLog.class)).isZero();
    }

    @Test
    void copiesTitleAndCoverInTheUser() {
        service.addRating("anna", bookId, 8);

        var vote = mongoTemplate.findAll(User.class).getFirst().getRatings().getFirst();
        assertThat(vote.getBookId()).isEqualTo(bookId);
        assertThat(vote.getTitle()).isEqualTo("Dune");
        assertThat(vote.getCoverImage()).isEqualTo("dune.jpg");
    }

    @Test
    void refusedVotesDoNotChangeTheBook() {
        service.addRating("anna", bookId, 8);

        assertThatThrownBy(() -> service.addRating("anna", bookId, 3)).isInstanceOf(InvalidDataException.class);
        assertThatThrownBy(() -> service.addRating("bruno", bookId, 11)).isInstanceOf(InvalidDataException.class);
        assertThatThrownBy(() -> service.addRating("nessuno", bookId, 3)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.addRating("bruno", new ObjectId().toHexString(), 3))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.addRating("bruno", "non-un-id", 3)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.changeRating("bruno", bookId, 3)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.removeRating("bruno", bookId)).isInstanceOf(NotFoundException.class);

        assertStored(8.0, 1);
    }

    @Test
    void simultaneousVotesAreAllCounted() {
        IntStream.range(0, 40).forEach(i -> insertUser("utente" + i));

        IntStream.range(0, 40).parallel().forEach(i -> service.addRating("utente" + i, bookId, i % 10 + 1));

        assertStored(5.5, 40);
    }

    @Test
    void failedUpdatesOfTheSameBookAddUpInOneEvent() {
        service.addRating("anna", bookId, 8);
        doThrow(new DataAccessResourceFailureException("giù"))
                .when(bookRepository).updateRating(any(), anyInt(), anyInt());

        BookRatingDTO answer = service.addRating("bruno", bookId, 5);
        service.addRating("carla", bookId, 10);
        service.changeRating("anna", bookId, 6);

        assertThat(answer).isEqualTo(new BookRatingDTO(bookId, 5, null, null));
        assertStored(8.0, 1);
        List<SyncLog> events = mongoTemplate.findAll(SyncLog.class);
        assertThat(events).hasSize(1);
        assertThat(events.getFirst().getTarget()).isEqualTo(SyncTarget.MONGO_BOOK_RATING);
        assertThat(events.getFirst().getEntityId()).isEqualTo(bookId);
        assertThat(((Number) events.getFirst().getPayload().get("sumDelta")).intValue()).isEqualTo(13);
        assertThat(((Number) events.getFirst().getPayload().get("countDelta")).intValue()).isEqualTo(2);
    }

    /** L'evento preso in carico tra le due scritture nel log si divide in due: il risultato non cambia. */
    @Test
    void countAndSumCanBeAppliedOneAfterTheOther() {
        bookRepository.updateRating(bookId, 0, 1);
        bookRepository.updateRating(bookId, 7, 0);
        assertStored(7.0, 1);

        bookRepository.updateRating(bookId, 0, -1);
        bookRepository.updateRating(bookId, -7, 0);
        assertStored(0.0, 0);
    }

    @Test
    void theVoteStaysInTheUserEvenIfTheLogFails() {
        doThrow(new DataAccessResourceFailureException("giù"))
                .when(bookRepository).updateRating(any(), anyInt(), anyInt());
        doThrow(new DataAccessResourceFailureException("giù"))
                .when(syncLogService).enqueueDelta(any(), any(), any(), any(), anyLong());

        assertThatCode(() -> service.addRating("anna", bookId, 8)).doesNotThrowAnyException();
    }

    private void insertUser(String username) {
        User user = new User();
        user.setUsername(username);
        user.setFullName(username);
        user.setEmail(username + "@example.com");
        mongoTemplate.insert(user);
    }

    private void assertRating(BookRatingDTO answer, Integer vote, double average, int count) {
        assertThat(answer.userRating()).isEqualTo(vote);
        assertThat(answer.rating()).isCloseTo(average, within(1e-9));
        assertThat(answer.numRating()).isEqualTo(count);
    }

    private void assertStored(double average, int count) {
        Book stored = mongoTemplate.findById(bookId, Book.class);
        assertThat(stored.getRating()).isCloseTo(average, within(1e-9));
        assertThat(stored.getNumRating()).isEqualTo(count);
    }
}

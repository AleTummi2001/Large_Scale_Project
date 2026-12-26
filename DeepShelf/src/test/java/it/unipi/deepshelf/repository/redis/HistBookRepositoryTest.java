package it.unipi.deepshelf.repository.redis;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import it.unipi.deepshelf.model.redis.HistBookEntry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.redis.test.autoconfigure.DataRedisTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;

/** Richiede Redis su localhost:6379. Usa solo le chiavi di un utente di prova e le cancella. */
@DataRedisTest
@Import(HistBookRepository.class)
class HistBookRepositoryTest {

    private static final String USER = "test-histbook";
    private static final String BOOKS = "user:test-histbook:histbook";
    private static final String INFO = "user:test-histbook:histbook:info";

    @Autowired
    private HistBookRepository repository;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @BeforeEach
    @AfterEach
    void deleteTestKeys() {
        redisTemplate.delete(List.of(BOOKS, INFO));
    }

    @Test
    void theLastOpenedBookComesFirst() {
        repository.save(USER, book(1), 1);
        repository.save(USER, book(2), 2);
        repository.save(USER, book(1), 3);

        assertThat(repository.findAll(USER)).containsExactly(book(1), book(2));
    }

    @Test
    void keepsTheLast20BooksInBothKeys() {
        for (int i = 1; i <= 25; i++) {
            repository.save(USER, book(i), i);
        }

        List<HistBookEntry> books = repository.findAll(USER);
        assertThat(books).hasSize(20);
        assertThat(books.getFirst()).isEqualTo(book(25));
        assertThat(books.getLast()).isEqualTo(book(6));
        assertThat(redisTemplate.opsForHash().size(INFO)).isEqualTo(40);
    }

    @Test
    void reopeningABookWhenFullRemovesNothing() {
        for (int i = 1; i <= 20; i++) {
            repository.save(USER, book(i), i);
        }
        repository.save(USER, book(1), 21);

        List<HistBookEntry> books = repository.findAll(USER);
        assertThat(books).hasSize(20).contains(book(2));
        assertThat(books.getFirst()).isEqualTo(book(1));
    }

    @Test
    void reopeningABookUpdatesTitleAndCover() {
        repository.save(USER, new HistBookEntry("1", "Old title", "old.jpg"), 1);
        repository.save(USER, new HistBookEntry("1", "New title", null), 2);

        assertThat(repository.findAll(USER)).containsExactly(new HistBookEntry("1", "New title", null));
        assertThat(redisTemplate.opsForHash().size(INFO)).isEqualTo(1);
    }

    @Test
    void theHistoryDoesNotExpire() {
        repository.save(USER, book(1), 1);

        assertThat(redisTemplate.getExpire(BOOKS)).isEqualTo(-1);
        assertThat(redisTemplate.getExpire(INFO)).isEqualTo(-1);
    }

    @Test
    void simultaneousVisitsKeepTheTwoKeysAligned() throws Exception {
        try (ExecutorService clicks = Executors.newFixedThreadPool(4)) {
            List<Future<Boolean>> results = clicks.invokeAll(IntStream.rangeClosed(1, 60)
                    .<Callable<Boolean>>mapToObj(i -> () -> save(i)).toList());
            for (Future<Boolean> result : results) {
                result.get();
            }
        }

        assertThat(repository.findAll(USER)).hasSize(20).allSatisfy(book -> {
            assertThat(book.title()).isEqualTo("Title " + book.bookId());
            assertThat(book.coverImage()).isEqualTo(book.bookId() + ".jpg");
        });
        assertThat(redisTemplate.opsForHash().size(INFO)).isEqualTo(40);
    }

    private boolean save(int number) {
        try {
            repository.save(USER, book(number), number);
            return true;
        } catch (OptimisticLockingFailureException exception) {
            return false;
        }
    }

    private HistBookEntry book(int number) {
        return new HistBookEntry(String.valueOf(number), "Title " + number, number + ".jpg");
    }
}

package it.unipi.deepshelf.repository.redis;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import it.unipi.deepshelf.model.redis.HistBookEntry;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class HistBookRepository {

    public static final int MAX_BOOKS = 20;

    private static final int MAX_ATTEMPTS = 5;

    private final StringRedisTemplate redisTemplate;

    public HistBookRepository(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /** Se un'altra visita dello stesso utente cambia la cronologia nel frattempo, si riprova. */
    public void save(String username, HistBookEntry book, long visitedAt) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            if (trySave(username, book, visitedAt)) {
                return;
            }
        }
        throw new OptimisticLockingFailureException("Cronologia modificata da altre visite");
    }

    public List<HistBookEntry> findAll(String username) {
        List<Object> result = redisTemplate.execute(new Transaction() {
            @Override
            List<Object> run(RedisOperations<String, String> redis) {
                redis.multi();
                redis.opsForZSet().reverseRange(booksKey(username), 0, -1);
                redis.opsForHash().entries(infoKey(username));
                return redis.exec();
            }
        });
        Set<?> bookIds = (Set<?>) result.get(0);
        Map<?, ?> info = (Map<?, ?>) result.get(1);
        return bookIds.stream()
                .map(id -> new HistBookEntry((String) id,
                        (String) info.get(titleField(id)), (String) info.get(coverField(id))))
                .toList();
    }

    private boolean trySave(String username, HistBookEntry book, long visitedAt) {
        String booksKey = booksKey(username);
        String infoKey = infoKey(username);
        List<Object> result = redisTemplate.execute(new Transaction() {
            @Override
            List<Object> run(RedisOperations<String, String> redis) {
                redis.watch(booksKey);
                List<String> removed = booksToRemove(redis.opsForZSet().range(booksKey, 0, -1), book.bookId());

                redis.multi();
                redis.opsForZSet().add(booksKey, book.bookId(), visitedAt);
                redis.opsForHash().put(infoKey, titleField(book.bookId()), book.title());
                if (book.coverImage() == null) {
                    redis.opsForHash().delete(infoKey, coverField(book.bookId()));
                } else {
                    redis.opsForHash().put(infoKey, coverField(book.bookId()), book.coverImage());
                }
                for (String bookId : removed) {
                    redis.opsForZSet().remove(booksKey, bookId);
                    redis.opsForHash().delete(infoKey, titleField(bookId), coverField(bookId));
                }
                return redis.exec();
            }
        });
        return result != null && !result.isEmpty();
    }

    /** I libri arrivano dal più vecchio: si tolgono i primi, lasciando il posto per quello appena aperto. */
    private static List<String> booksToRemove(Set<String> bookIds, String openedBookId) {
        List<String> others = new ArrayList<>(bookIds);
        others.remove(openedBookId);
        return others.subList(0, Math.max(0, others.size() - MAX_BOOKS + 1));
    }

    private static String booksKey(String username) {
        return "user:" + username + ":histbook";
    }

    private static String infoKey(String username) {
        return "user:" + username + ":histbook:info";
    }

    private static String titleField(Object bookId) {
        return bookId + ":title";
    }

    private static String coverField(Object bookId) {
        return bookId + ":cover";
    }

    /** Tiene WATCH, MULTI ed EXEC sulla stessa connessione. */
    private abstract static class Transaction implements SessionCallback<List<Object>> {

        abstract List<Object> run(RedisOperations<String, String> redis);

        @Override
        @SuppressWarnings("unchecked")
        public <K, V> List<Object> execute(RedisOperations<K, V> operations) throws DataAccessException {
            return run((RedisOperations<String, String>) operations);
        }
    }
}

package it.unipi.deepshelf.repository.neo4j;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import it.unipi.deepshelf.model.neo4j.BookNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.neo4j.test.autoconfigure.DataNeo4jTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.neo4j.core.Neo4jClient;

/** Richiede Neo4j avviato e NEO4J_PASSWORD. Ogni test è una transazione annullata alla fine: non lascia nodi. */
@DataNeo4jTest
@Import(BookNodeRepository.class)
class BookNodeRepositoryTest {

    @Autowired
    private BookNodeRepository repository;

    @Autowired
    private Neo4jClient neo4jClient;

    @Test
    void savingTwiceUpdatesTheSameNode() {
        repository.save(new BookNode("test-1", "Old title", "old.jpg"));
        repository.save(new BookNode("test-1", "New title", "new.jpg"));

        assertThat(findNodes("test-1")).containsExactly(
                Map.of("bookId", "test-1", "title", "New title", "cover", "new.jpg"));
    }

    @Test
    void aMissingCoverIsNotWritten() {
        repository.save(new BookNode("test-1", "Title", "cover.jpg"));
        repository.save(new BookNode("test-1", "Title", null));

        assertThat(findNodes("test-1")).containsExactly(Map.of("bookId", "test-1", "title", "Title"));
    }

    @Test
    void savingABlockTwiceCreatesNoDuplicates() {
        long before = repository.count();
        List<BookNode> books = List.of(
                new BookNode("test-1", "First", "first.jpg"),
                new BookNode("test-2", "Second", null));

        repository.saveAll(books);
        repository.saveAll(books);

        assertThat(repository.count()).isEqualTo(before + 2);
        assertThat(findNodes("test-1")).containsExactly(
                Map.of("bookId", "test-1", "title", "First", "cover", "first.jpg"));
        assertThat(findNodes("test-2")).containsExactly(Map.of("bookId", "test-2", "title", "Second"));
    }

    private List<Map<String, Object>> findNodes(String bookId) {
        return neo4jClient.query("MATCH (b:Book {bookId: $bookId}) RETURN properties(b) AS book")
                .bind(bookId).to("bookId")
                .fetch().all().stream()
                .map(row -> {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> book = (Map<String, Object>) row.get("book");
                    return book;
                })
                .toList();
    }
}

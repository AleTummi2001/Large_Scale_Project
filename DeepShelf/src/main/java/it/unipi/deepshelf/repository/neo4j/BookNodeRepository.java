package it.unipi.deepshelf.repository.neo4j;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import it.unipi.deepshelf.model.neo4j.BookNode;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Repository;

@Repository
public class BookNodeRepository {

    private final Neo4jClient neo4jClient;

    public BookNodeRepository(Neo4jClient neo4jClient) {
        this.neo4jClient = neo4jClient;
    }

    public void createConstraint() {
        neo4jClient.query("""
                CREATE CONSTRAINT book_id IF NOT EXISTS
                FOR (b:Book) REQUIRE b.bookId IS UNIQUE
                """).run();
    }

    /** Crea il nodo o, se esiste, lo aggiorna. Con cover null la proprietà non viene scritta. */
    public void save(BookNode book) {
        neo4jClient.query("""
                MERGE (b:Book {bookId: $bookId})
                SET b.title = $title, b.cover = $cover
                """).bindAll(toMap(book)).run();
    }

    /** Come save, ma per un blocco di libri con una sola richiesta. */
    public void saveAll(List<BookNode> books) {
        neo4jClient.query("""
                UNWIND $books AS book
                MERGE (b:Book {bookId: book.bookId})
                SET b.title = book.title, b.cover = book.cover
                """).bind(books.stream().map(this::toMap).toList()).to("books").run();
    }

    public long count() {
        return neo4jClient.query("MATCH (b:Book) RETURN count(b)")
                .fetchAs(Long.class).one().orElse(0L);
    }

    private Map<String, Object> toMap(BookNode book) {
        Map<String, Object> properties = new HashMap<>();
        properties.put("bookId", book.bookId());
        properties.put("title", book.title());
        properties.put("cover", book.cover());
        return properties;
    }
}

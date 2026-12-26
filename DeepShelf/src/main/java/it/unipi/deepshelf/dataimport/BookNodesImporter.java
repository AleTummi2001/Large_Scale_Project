package it.unipi.deepshelf.dataimport;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Stream;

import it.unipi.deepshelf.model.mongodb.Book;
import it.unipi.deepshelf.model.neo4j.BookNode;
import it.unipi.deepshelf.repository.neo4j.BookNodeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

@Component
@Profile("book-nodes")
public class BookNodesImporter {

    private static final Logger log = LoggerFactory.getLogger(BookNodesImporter.class);
    private static final int BATCH_SIZE = 1000;

    private final MongoTemplate mongoTemplate;
    private final BookNodeRepository bookNodeRepository;

    public BookNodesImporter(MongoTemplate mongoTemplate, BookNodeRepository bookNodeRepository) {
        this.mongoTemplate = mongoTemplate;
        this.bookNodeRepository = bookNodeRepository;
    }

    public void importNodes() {
        bookNodeRepository.createConstraint();

        Query query = new Query();
        query.fields().include("title", "coverImage");

        long read = 0;
        try (Stream<Book> books = mongoTemplate.stream(query, Book.class)) {
            Iterator<Book> iterator = books.iterator();
            while (iterator.hasNext()) {
                List<BookNode> batch = new ArrayList<>(BATCH_SIZE);
                while (batch.size() < BATCH_SIZE && iterator.hasNext()) {
                    Book book = iterator.next();
                    batch.add(new BookNode(book.getBookId(), book.getTitle(), book.getCoverImage()));
                }
                bookNodeRepository.saveAll(batch);
                read += batch.size();
            }
        }

        long nodes = bookNodeRepository.count();
        log.info("Libri letti da MongoDB: {}, nodi Book in Neo4j: {}", read, nodes);
        if (nodes != read) {
            log.warn("I due numeri sono diversi: in Neo4j ci sono nodi di libri che non sono in MongoDB.");
        }
    }
}

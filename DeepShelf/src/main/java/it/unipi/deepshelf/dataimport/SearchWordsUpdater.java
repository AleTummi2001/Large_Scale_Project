package it.unipi.deepshelf.dataimport;

import java.util.Iterator;
import java.util.stream.Stream;

import it.unipi.deepshelf.model.mongodb.Book;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;

@Component
@Profile("import")
public class SearchWordsUpdater {

    private static final Logger log = LoggerFactory.getLogger(SearchWordsUpdater.class);
    private static final int BATCH_SIZE = 1000;

    private final MongoTemplate mongoTemplate;

    public SearchWordsUpdater(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    /** Aggiunge titleWords e authorWords ai libri che non li hanno, senza toccare gli altri campi. */
    public long addMissingWords() {
        Query missing = new Query(new Criteria().orOperator(
                Criteria.where("titleWords").exists(false),
                Criteria.where("authorWords").exists(false)));
        missing.fields().include("title", "author");

        long updated = 0;
        try (Stream<Book> books = mongoTemplate.stream(missing, Book.class)) {
            Iterator<Book> iterator = books.iterator();
            while (iterator.hasNext()) {
                BulkOperations batch = mongoTemplate.bulkOps(BulkOperations.BulkMode.UNORDERED, Book.class);
                for (int i = 0; i < BATCH_SIZE && iterator.hasNext(); i++) {
                    Book book = iterator.next();
                    // I setter calcolano le parole
                    book.setTitle(book.getTitle());
                    book.setAuthor(book.getAuthor());
                    batch.updateOne(Query.query(Criteria.where("_id").is(book.getBookId())),
                            new Update().set("titleWords", book.getTitleWords())
                                    .set("authorWords", book.getAuthorWords()));
                }
                updated += batch.execute().getModifiedCount();
            }
        }
        log.info("Libri aggiornati con le parole di ricerca: {}", updated);
        return updated;
    }
}

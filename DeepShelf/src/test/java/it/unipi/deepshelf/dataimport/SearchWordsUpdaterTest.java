package it.unipi.deepshelf.dataimport;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import it.unipi.deepshelf.model.mongodb.Book;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

/** Richiede MongoDB su localhost:27017. Usa il database deepshelf_test, non quello dell'applicazione. */
@DataMongoTest(properties = "spring.mongodb.uri=mongodb://localhost:27017/deepshelf_test")
class SearchWordsUpdaterTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    @BeforeEach
    void emptyCollection() {
        mongoTemplate.remove(new Query(), Book.class);
    }

    @Test
    void addsTheWordsWithoutChangingTheOtherFields() {
        Document old = new Document("title", "The Hunger Games")
                .append("author", new Document("fullName", "Suzanne Collins"))
                .append("pages", 374);
        mongoTemplate.getCollection("books").insertOne(old);

        SearchWordsUpdater updater = new SearchWordsUpdater(mongoTemplate);
        assertThat(updater.addMissingWords()).isEqualTo(1);

        assertThat(mongoTemplate.getCollection("books").find().first()).isEqualTo(new Document(old)
                .append("titleWords", List.of("the", "hunger", "games"))
                .append("authorWords", List.of("suzanne", "collins")));
        assertThat(updater.addMissingWords()).isZero();
    }
}

package it.unipi.deepshelf.dataimport;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import it.unipi.deepshelf.model.mongodb.Author;
import it.unipi.deepshelf.model.mongodb.Book;
import it.unipi.deepshelf.model.mongodb.Genre;
import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

/** Richiede MongoDB su localhost:27017. Usa il database deepshelf_test, non quello dell'applicazione. */
@DataMongoTest(properties = "spring.mongodb.uri=mongodb://localhost:27017/deepshelf_test")
class CatalogImporterTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    @TempDir
    private Path datasetDir;

    @BeforeEach
    void prepare() throws IOException {
        mongoTemplate.remove(new Query(), Book.class);
        mongoTemplate.remove(new Query(), Author.class);
        mongoTemplate.remove(new Query(), Genre.class);

        Files.write(datasetDir.resolve("authors.json"), List.of(
                "{\"Name\": \"Suzanne Collins\", \"Country\": \"United States\"}",
                "{\"Name\": \"Mike Richardson\"}"));
        Files.write(datasetDir.resolve("books.json"), List.of(
                "{\"Title\": \"The Hunger Games\", \"Author\": \"Suzanne Collins\", \"RatingAvg\": 0.0, "
                        + "\"Genres\": [\"Dystopia\", \"Books\"], \"Pages\": 374, \"Price\": 0.0, \"NumRating\": 0}",
                "{\"Title\": \"Boris the Bear #1\", \"Author\": \"Mike Richardson\", "
                        + "\"Genres\": [\"Comics\"], \"Cover_Artists\": [\"James Dean Smith\"], \"Pages\": 0, \"Price\": 1.5}"));
    }

    @Test
    void embedsTheAuthorInTheBook() throws IOException {
        new CatalogImporter(mongoTemplate, datasetDir).importCatalog();

        Book book = findBook("The Hunger Games");
        Author author = mongoTemplate.findById(book.getAuthor().getAuthorId(), Author.class);
        assertThat(author.getName()).isEqualTo("Suzanne Collins");
        assertThat(book.getAuthor().getFullName()).isEqualTo("Suzanne Collins");
        assertThat(book.getPages()).isEqualTo(374);
        assertThat(book.getComments()).isEmpty();
        assertThat(book.getCoverArtist()).isNull();

        assertThat(findBook("Boris the Bear #1").getCoverArtist()).containsExactly("James Dean Smith");
        assertThat(mongoTemplate.findAll(Genre.class)).extracting(Genre::getName)
                .containsExactlyInAnyOrder("Dystopia", "Books", "Comics");
    }

    @Test
    void doesNotWriteZeroPagesOrPriceAndAllowsAddingThemLater() throws IOException {
        new CatalogImporter(mongoTemplate, datasetDir).importCatalog();

        Query comic = Query.query(Criteria.where("title").is("Boris the Bear #1"));
        Query novel = Query.query(Criteria.where("title").is("The Hunger Games"));
        assertThat(mongoTemplate.findOne(comic, Document.class, "books")).doesNotContainKey("pages")
                .containsEntry("price", 1.5);
        assertThat(mongoTemplate.findOne(novel, Document.class, "books")).doesNotContainKey("price")
                .containsEntry("pages", 374);

        mongoTemplate.updateFirst(comic, Update.update("pages", 32), Book.class);
        assertThat(findBook("Boris the Bear #1").getPages()).isEqualTo(32);
    }

    @Test
    void secondRunDoesNotCreateDuplicates() throws IOException {
        CatalogImporter importer = new CatalogImporter(mongoTemplate, datasetDir);
        importer.importCatalog();
        importer.importCatalog();

        assertThat(mongoTemplate.count(new Query(), Book.class)).isEqualTo(2);
        assertThat(mongoTemplate.count(new Query(), Author.class)).isEqualTo(2);
        assertThat(mongoTemplate.count(new Query(), Genre.class)).isEqualTo(3);
    }

    private Book findBook(String title) {
        return mongoTemplate.findAll(Book.class).stream()
                .filter(book -> title.equals(book.getTitle())).findFirst().orElseThrow();
    }
}

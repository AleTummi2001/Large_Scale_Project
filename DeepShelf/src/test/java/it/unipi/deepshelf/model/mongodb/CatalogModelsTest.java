package it.unipi.deepshelf.model.mongodb;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.IndexInfo;
import org.springframework.data.mongodb.core.query.Query;

/** Richiede MongoDB su localhost:27017. Usa il database deepshelf_test, non quello dell'applicazione. */
@DataMongoTest(properties = "spring.mongodb.uri=mongodb://localhost:27017/deepshelf_test")
class CatalogModelsTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    @BeforeEach
    void emptyCollections() {
        // Si svuotano le collezioni senza eliminarle, per conservare gli indici creati all'avvio
        mongoTemplate.remove(new Query(), Book.class);
        mongoTemplate.remove(new Query(), Author.class);
        mongoTemplate.remove(new Query(), Genre.class);
    }

    @Test
    void createsTheIndexesOfTheDesign() {
        assertThat(indexNames(Book.class)).containsExactlyInAnyOrder("_id_", "titleWords", "author.fullName", "authorWords",
                "genres", "publishYear", "rating_title_id", "shelfInstance", "penciler", "coverArtist");
        assertThat(indexNames(Author.class)).containsExactlyInAnyOrder("_id_", "shelfInstance");
        assertThat(indexNames(Genre.class)).containsExactlyInAnyOrder("_id_", "shelfInstance");

        assertThat(mongoTemplate.indexOps(Book.class).getIndexInfo())
                .filteredOn(index -> index.getPartialFilterExpression() != null)
                .extracting(IndexInfo::getName)
                .containsExactlyInAnyOrder("penciler", "coverArtist");
    }

    @Test
    void savesABookWithoutTheComicsFields() {
        Author author = new Author();
        author.setName("Suzanne Collins");
        mongoTemplate.insert(author);

        Book book = new Book();
        book.setTitle("The Hunger Games");
        book.setAuthor(new BookAuthor(author.getAuthorId(), author.getName()));
        book.setGenres(List.of("Dystopia", Book.TYPE_BOOKS));
        book.getComments().add(new Comment("anna", "Bellissimo"));
        mongoTemplate.insert(book);

        Document saved = mongoTemplate.getCollection("books").find().first();
        assertThat(saved).doesNotContainKeys("penciler", "coverArtist", "bookId");
        assertThat(saved.get("_id")).isInstanceOf(ObjectId.class);
        assertThat(saved.getEmbedded(List.of("author", "authorId"), Object.class))
                .isEqualTo(new ObjectId(author.getAuthorId()));

        Book read = mongoTemplate.findById(book.getBookId(), Book.class);
        assertThat(read.getAuthor().getAuthorId()).isEqualTo(author.getAuthorId());
        assertThat(read.getComments()).singleElement()
                .satisfies(comment -> assertThat(comment.getCommentId()).isNotBlank());
        assertThat(read.getNumRating()).isZero();
        assertThat(read.getShelfInstance()).isZero();
    }

    @Test
    void savesAComicOfAnUnknownAuthor() {
        Book comic = new Book();
        comic.setTitle("Strange Tales");
        comic.setAuthor(BookAuthor.unknown());
        comic.setGenres(List.of(Book.TYPE_COMICS));
        comic.setPenciler(List.of("Gene Colan"));
        mongoTemplate.insert(comic);

        Book read = mongoTemplate.findById(comic.getBookId(), Book.class);
        assertThat(read.getAuthor().getFullName()).isEqualTo(BookAuthor.UNKNOWN);
        assertThat(read.getAuthor().getAuthorId()).isNull();
        assertThat(read.getPenciler()).containsExactly("Gene Colan");
    }

    @Test
    void rejectsTwoGenresWithTheSameName() {
        mongoTemplate.insert(new Genre("Fantasy"));

        assertThatThrownBy(() -> mongoTemplate.insert(new Genre("Fantasy")))
                .isInstanceOf(DuplicateKeyException.class);
    }

    private List<String> indexNames(Class<?> collection) {
        return mongoTemplate.indexOps(collection).getIndexInfo().stream().map(IndexInfo::getName).toList();
    }
}

package it.unipi.deepshelf.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.LocalDate;
import java.util.List;

import it.unipi.deepshelf.dto.AuthorCreateRequest;
import it.unipi.deepshelf.dto.AuthorDTO;
import it.unipi.deepshelf.dto.BookCreateRequest;
import it.unipi.deepshelf.dto.BookDetailsDTO;
import it.unipi.deepshelf.dto.BookPreviewDTO;
import it.unipi.deepshelf.dto.BookSearchRequest;
import it.unipi.deepshelf.dto.BookType;
import it.unipi.deepshelf.model.mongodb.Author;
import it.unipi.deepshelf.model.mongodb.Book;
import it.unipi.deepshelf.model.mongodb.Genre;
import it.unipi.deepshelf.model.mongodb.SyncLog;
import it.unipi.deepshelf.model.mongodb.SyncStatus;
import it.unipi.deepshelf.model.mongodb.SyncTarget;
import it.unipi.deepshelf.model.neo4j.BookNode;
import it.unipi.deepshelf.repository.mongodb.AuthorRepository;
import it.unipi.deepshelf.repository.mongodb.BookRepository;
import it.unipi.deepshelf.repository.mongodb.BookSearchRepository;
import it.unipi.deepshelf.repository.mongodb.GenreRepository;
import it.unipi.deepshelf.repository.mongodb.SyncLogAtomicRepository;
import it.unipi.deepshelf.repository.neo4j.BookNodeRepository;
import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.neo4j.driver.exceptions.ServiceUnavailableException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.mongodb.test.autoconfigure.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** Richiede MongoDB su localhost:27017. Usa il database deepshelf_test, non quello dell'applicazione. */
@DataMongoTest(properties = "spring.mongodb.uri=mongodb://localhost:27017/deepshelf_test")
@Import({BookAdminService.class, AuthorAdminService.class, BookSearchService.class, BookRepository.class,
        AuthorRepository.class, GenreRepository.class, BookSearchRepository.class, SyncLogService.class,
        SyncLogAtomicRepository.class})
class CatalogAdminServicesTest {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private BookAdminService bookAdminService;

    @Autowired
    private AuthorAdminService authorAdminService;

    @Autowired
    private BookSearchService bookSearchService;

    @MockitoBean
    private BookNodeRepository bookNodeRepository;

    @BeforeEach
    void prepare() {
        mongoTemplate.remove(new Query(), Book.class);
        mongoTemplate.remove(new Query(), Author.class);
        mongoTemplate.remove(new Query(), Genre.class);
        mongoTemplate.remove(new Query(), SyncLog.class);
        mongoTemplate.insert(List.of(new Genre("Fiction"), new Genre("Books"), new Genre("Comics")), Genre.class);
    }

    @Test
    void writesOnlyTheNameOfAMinimalAuthor() {
        AuthorDTO author = authorAdminService.addAuthor(author(" Elena Ferrante ", null, null));

        Document saved = mongoTemplate.getCollection("authors").find().first();
        assertThat(saved.get("_id")).isEqualTo(new ObjectId(author.authorId()));
        assertThat(saved.getString("name")).isEqualTo("Elena Ferrante");
        assertThat(saved.getLong("shelfInstance")).isZero();
        assertThat(saved.keySet()).containsExactlyInAnyOrder("_id", "name", "shelfInstance", "_class");
    }

    @Test
    void rejectsInvalidAuthors() {
        LocalDate date = LocalDate.of(1950, 1, 1);

        assertThatThrownBy(() -> authorAdminService.addAuthor(author("Unknown", null, null)))
                .isInstanceOf(InvalidDataException.class);
        assertThatThrownBy(() -> authorAdminService.addAuthor(author("A", date, date.minusDays(1))))
                .isInstanceOf(InvalidDataException.class);
        assertThat(mongoTemplate.count(new Query(), Author.class)).isZero();
    }

    @Test
    void addsABookThatTheSearchFinds() {
        String authorId = authorAdminService.addAuthor(author("Elena Ferrante", null, null)).authorId();

        BookDetailsDTO book = bookAdminService.addBook(
                book("L'amica geniale", BookType.BOOKS, authorId, null, List.of("Fiction"), null));

        assertThat(book.author().getFullName()).isEqualTo("Elena Ferrante");
        assertThat(book.genres()).containsExactly("Fiction", "Books");
        assertThat(bookSearchService.search(new BookSearchRequest("geniale", "ferrante", "Fiction", BookType.BOOKS,
                null, null, null, null, null, null)).books())
                .extracting(BookPreviewDTO::bookId).containsExactly(book.bookId());
        verify(bookNodeRepository).save(new BookNode(book.bookId(), "L'amica geniale", null));
        assertThat(mongoTemplate.count(new Query(), SyncLog.class)).isZero();
    }

    @Test
    void writesNoFieldForMissingData() {
        bookAdminService.addBook(book("Strange Tales", BookType.COMICS, null, true, List.of(), List.of(" ")));

        Document saved = mongoTemplate.getCollection("books").find().first();
        assertThat(saved.keySet()).containsExactlyInAnyOrder("_id", "title", "titleWords", "author", "authorWords",
                "genres", "numRating", "rating", "comments", "shelfInstance", "_class");
        assertThat(saved.getList("genres", String.class)).containsExactly("Comics");
        assertThat(saved.get("author", Document.class)).isEqualTo(new Document("fullName", "unknown"));
    }

    @Test
    void rejectsInvalidBooksWithoutWritingAnything() {
        String missingId = new ObjectId().toHexString();

        assertInvalid(book("A", BookType.ALL, null, true, null, null));
        assertInvalid(book("A", BookType.BOOKS, null, null, null, null));
        assertInvalid(book("A", BookType.BOOKS, missingId, true, null, null));
        assertInvalid(book("A", BookType.BOOKS, missingId, null, null, null));
        assertInvalid(book("A", BookType.BOOKS, "non-un-id", null, null, null));
        assertInvalid(book("A", BookType.BOOKS, null, true, List.of("Fiction", "Inesistente"), null));
        assertInvalid(book("A", BookType.BOOKS, null, true, List.of("Comics"), null));
        assertInvalid(book("A", BookType.BOOKS, null, true, null, List.of("Jack Kirby")));

        assertThat(mongoTemplate.count(new Query(), Book.class)).isZero();
        verifyNoInteractions(bookNodeRepository);
    }

    @Test
    void keepsTheBookAndRecordsTheEventWhenNeo4jIsDown() {
        doThrow(new ServiceUnavailableException("spento")).when(bookNodeRepository).save(any());

        BookDetailsDTO book = bookAdminService.addBook(book("A", BookType.BOOKS, null, true, null, null));

        assertThat(mongoTemplate.findById(book.bookId(), Book.class)).isNotNull();
        SyncLog event = mongoTemplate.findOne(new Query(), SyncLog.class);
        assertThat(event.getTarget()).isEqualTo(SyncTarget.NEO4J_BOOK);
        assertThat(event.getEntityId()).isEqualTo(book.bookId());
        assertThat(event.getStatus()).isEqualTo(SyncStatus.PENDING);
        assertThat(event.getPayload()).containsOnlyKeys("bookId", "title").containsEntry("title", "A");
    }

    private void assertInvalid(BookCreateRequest request) {
        assertThatThrownBy(() -> bookAdminService.addBook(request)).isInstanceOf(InvalidDataException.class);
    }

    private AuthorCreateRequest author(String name, LocalDate born, LocalDate died) {
        return new AuthorCreateRequest(name, null, " ", born, died, null, null);
    }

    private BookCreateRequest book(String title, BookType type, String authorId, Boolean unknownAuthor,
                                   List<String> genres, List<String> penciler) {
        return new BookCreateRequest(title, type, authorId, unknownAuthor, null, genres, null, null, null, null,
                null, null, null, null, null, penciler, null, null, null, null);
    }
}

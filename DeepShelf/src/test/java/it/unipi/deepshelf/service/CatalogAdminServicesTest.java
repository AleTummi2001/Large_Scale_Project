package it.unipi.deepshelf.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import it.unipi.deepshelf.dto.AuthorCreateRequest;
import it.unipi.deepshelf.dto.AuthorDTO;
import it.unipi.deepshelf.dto.AuthorUpdateRequest;
import it.unipi.deepshelf.dto.BookCreateRequest;
import it.unipi.deepshelf.dto.BookDetailsDTO;
import it.unipi.deepshelf.dto.BookPreviewDTO;
import it.unipi.deepshelf.dto.BookSearchRequest;
import it.unipi.deepshelf.dto.BookType;
import it.unipi.deepshelf.dto.BookUpdateRequest;
import it.unipi.deepshelf.dto.GenreDTO;
import it.unipi.deepshelf.model.mongodb.Author;
import it.unipi.deepshelf.model.mongodb.Book;
import it.unipi.deepshelf.model.mongodb.Comment;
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
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** Richiede MongoDB su localhost:27017. Usa il database deepshelf_test, non quello dell'applicazione. */
@DataMongoTest(properties = "spring.mongodb.uri=mongodb://localhost:27017/deepshelf_test")
@Import({BookAdminService.class, AuthorAdminService.class, GenreAdminService.class, BookSearchService.class, BookRepository.class,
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
    private GenreAdminService genreAdminService;

    @Autowired
    private SyncLogService syncLogService;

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

    @Test
    void updatesOnlyTheIndicatedFieldsOfABook() {
        String bookId = savedBook("Vecchio titolo", null, List.of("Fiction"));
        mongoTemplate.updateFirst(new Query(), new Update().push("comments", new Comment("anna", "Bello"))
                .set("rating", 8.0).set("numRating", 3).set("shelfInstance", 5), Book.class);

        BookDetailsDTO updated = bookAdminService.updateBook(bookId, bookUpdate("Città nuova", null, null, 300, null));

        assertThat(updated.title()).isEqualTo("Città nuova");
        Document saved = mongoTemplate.getCollection("books").find().first();
        assertThat(saved.getList("titleWords", String.class)).containsExactly("citta", "nuova");
        assertThat(saved.getInteger("pages")).isEqualTo(300);
        assertThat(saved.getInteger("numRating")).isEqualTo(3);
        assertThat(((Number) saved.get("shelfInstance")).intValue()).isEqualTo(5);
        assertThat(saved.getList("comments", Document.class)).hasSize(1);
        assertThat(saved.getList("genres", String.class)).containsExactly("Fiction", "Books");
        assertThat(targets()).containsExactlyInAnyOrder(SyncTarget.NEO4J_BOOK, SyncTarget.MONGO_SHELF_COPIES);
        assertThat(mongoTemplate.findAll(SyncLog.class)).allSatisfy(event -> {
            assertThat(event.getEntityId()).isEqualTo(bookId);
            assertThat(event.getOperation()).isEqualTo("UPDATE_BOOK");
            assertThat(event.getPayload()).isNullOrEmpty();
        });
    }

    @Test
    void registersNoEventWhenNoCopiedFieldChanges() {
        String bookId = savedBook("A", null, List.of("Fiction"));

        bookAdminService.updateBook(bookId, bookUpdate("A", null, List.of("Fiction"), 120, null));

        assertThat(mongoTemplate.findById(bookId, Book.class).getPages()).isEqualTo(120);
        assertThat(targets()).isEmpty();
    }

    @Test
    void changesAuthorAndRemembersTheOldOne() {
        String oldAuthor = authorAdminService.addAuthor(author("Autore Vecchio", null, null)).authorId();
        String newAuthor = authorAdminService.addAuthor(author("Autore Nuovo", null, null)).authorId();
        String bookId = savedBook("A", oldAuthor, List.of("Fiction"));

        bookAdminService.updateBook(bookId, bookUpdate(null, newAuthor, null, null, null));

        Document saved = mongoTemplate.getCollection("books").find().first();
        assertThat(saved.get("author", Document.class))
                .isEqualTo(new Document("authorId", new ObjectId(newAuthor)).append("fullName", "Autore Nuovo"));
        assertThat(saved.getList("authorWords", String.class)).containsExactly("autore", "nuovo");
        assertThat(targets()).containsExactlyInAnyOrder(
                SyncTarget.MONGO_SHELF_COPIES, SyncTarget.MONGO_SHELF_COUNTERS);
        assertThat(event(SyncTarget.MONGO_SHELF_COUNTERS).getPayload())
                .containsEntry("before", Map.of("authorId", oldAuthor, "genres", List.of("Fiction", "Books")))
                .containsEntry("after", Map.of("authorId", newAuthor, "genres", List.of("Fiction", "Books")));
    }

    @Test
    void addsReplacesAndRemovesTheGenresOfOneBook() {
        mongoTemplate.insert(List.of(new Genre("Fantasy"), new Genre("Romance"), new Genre("Adventure")), Genre.class);
        String bookId = savedBook("The Hunger Games", null, List.of("Fantasy"));
        String otherId = savedBook("Altro", null, List.of("Fantasy"));

        assertThat(genresAfter(bookId, List.of("Fantasy", "Romance"))).containsExactly("Fantasy", "Romance", "Books");
        assertThat(genresAfter(bookId, List.of("Fantasy"))).containsExactly("Fantasy", "Books");
        assertThat(genresAfter(bookId, List.of("Adventure"))).containsExactly("Adventure", "Books");

        assertThat(mongoTemplate.findById(otherId, Book.class).getGenres()).containsExactly("Fantasy", "Books");
        assertThat(mongoTemplate.count(new Query(), Genre.class)).isEqualTo(6);
        assertThat(targets()).containsExactlyInAnyOrder(
                SyncTarget.MONGO_SHELF_COPIES, SyncTarget.MONGO_SHELF_COUNTERS);
        assertThat(event(SyncTarget.MONGO_SHELF_COUNTERS).getPayload())
                .containsEntry("before", Map.of("genres", List.of("Fantasy", "Books")))
                .containsEntry("after", Map.of("genres", List.of("Adventure", "Books")));

        assertThat(genresAfter(bookId, List.of())).containsExactly("Books");
    }

    @Test
    void registersANewEventWhenTheOldOneIsAlreadyBeingProcessed() {
        mongoTemplate.insert(List.of(new Genre("Fantasy"), new Genre("Romance")), Genre.class);
        String bookId = savedBook("A", null, List.of("Fiction"));
        genresAfter(bookId, List.of("Fantasy"));
        syncLogService.claimNext("prova");
        syncLogService.claimNext("prova");

        genresAfter(bookId, List.of("Romance"));

        assertThat(targets()).hasSize(4);
        SyncLog waiting = mongoTemplate.findOne(Query.query(Criteria.where("status").is(SyncStatus.PENDING)
                .and("target").is(SyncTarget.MONGO_SHELF_COUNTERS)), SyncLog.class);
        assertThat(waiting.getPayload())
                .containsEntry("before", Map.of("genres", List.of("Fantasy", "Books")))
                .containsEntry("after", Map.of("genres", List.of("Romance", "Books")));
    }

    @Test
    void removesOptionalFieldsFromTheDocument() {
        String bookId = savedBook("A", null, List.of("Fiction"));
        mongoTemplate.updateFirst(new Query(), new Update().set("coverImage", "http://x").set("pages", 10), Book.class);

        bookAdminService.updateBook(bookId, bookUpdate(null, null, null, null, List.of("coverImage", "pages", "price")));

        assertThat(mongoTemplate.getCollection("books").find().first()).doesNotContainKeys("coverImage", "pages", "price");
        assertThat(targets()).containsExactlyInAnyOrder(SyncTarget.NEO4J_BOOK, SyncTarget.MONGO_SHELF_COPIES);
    }

    @Test
    void rejectsInvalidBookUpdatesWithoutWritingAnything() {
        String bookId = savedBook("A", null, List.of("Fiction"));
        Document before = mongoTemplate.getCollection("books").find().first();

        for (BookUpdateRequest request : List.of(
                bookUpdate(" ", null, null, null, null),
                bookUpdate("B", new ObjectId().toHexString(), null, null, null),
                bookUpdate("B", null, List.of("Inesistente"), null, null),
                bookUpdate("B", null, List.of("Comics"), null, null),
                bookUpdate("B", null, null, null, List.of("title")),
                bookUpdate("B", null, null, null, List.of("comments")),
                bookUpdate("B", null, null, 10, List.of("pages")),
                new BookUpdateRequest("B", null, null, null, null, null, null, null, null, null, null, null, null,
                        null, List.of("Jack Kirby"), null, null, null, null, null))) {
            assertThatThrownBy(() -> bookAdminService.updateBook(bookId, request))
                    .isInstanceOf(InvalidDataException.class);
        }
        for (String id : List.of("non-un-id", new ObjectId().toHexString())) {
            assertThatThrownBy(() -> bookAdminService.updateBook(id, bookUpdate("B", null, null, null, null)))
                    .isInstanceOf(NotFoundException.class);
        }
        assertThat(mongoTemplate.getCollection("books").find().first()).isEqualTo(before);
        assertThat(targets()).isEmpty();
    }

    @Test
    void propagatesOnlyTheNameOfAnAuthor() {
        String authorId = authorAdminService.addAuthor(author("Elena", null, null)).authorId();

        authorAdminService.updateAuthor(authorId, authorUpdate(null, null, "Italia", null));
        assertThat(targets()).isEmpty();

        authorAdminService.updateAuthor(authorId, authorUpdate("Elena F.", null, null, null));
        AuthorDTO updated = authorAdminService.updateAuthor(
                authorId, authorUpdate("Elena Ferrante", null, null, List.of("country")));

        assertThat(updated.name()).isEqualTo("Elena Ferrante");
        assertThat(mongoTemplate.getCollection("authors").find().first())
                .containsEntry("name", "Elena Ferrante").doesNotContainKey("country");
        assertThat(targets()).containsExactlyInAnyOrder(SyncTarget.MONGO_BOOK_AUTHOR, SyncTarget.MONGO_SHELF_COPIES);
        assertThat(event(SyncTarget.MONGO_BOOK_AUTHOR).getEntityId()).isEqualTo(authorId);
    }

    @Test
    void checksTheDatesAgainstTheSavedOnes() {
        LocalDate born = LocalDate.of(1950, 1, 1);
        String authorId = authorAdminService.addAuthor(author("A", born, null)).authorId();

        assertThatThrownBy(() -> authorAdminService.updateAuthor(
                authorId, authorUpdate(null, born.minusDays(1), null, null))).isInstanceOf(InvalidDataException.class);
        assertThatThrownBy(() -> authorAdminService.updateAuthor(authorId, authorUpdate("unknown", null, null, null)))
                .isInstanceOf(InvalidDataException.class);
        assertThatThrownBy(() -> authorAdminService.updateAuthor("x", authorUpdate("B", null, null, null)))
                .isInstanceOf(NotFoundException.class);
        assertThat(authorAdminService.updateAuthor(authorId,
                authorUpdate(null, born.minusDays(1), null, List.of("born"))).died()).isEqualTo("1949-12-31");
    }

    @Test
    void addsAGenreOnlyOnce() {
        assertThat(genreAdminService.addGenre(new GenreDTO(" Solarpunk ")).name()).isEqualTo("Solarpunk");

        assertThatThrownBy(() -> genreAdminService.addGenre(new GenreDTO("Solarpunk")))
                .isInstanceOf(ConflictException.class);
        assertThat(mongoTemplate.getCollection("genres").find(new Document("_id", "Solarpunk")).first())
                .containsEntry("shelfInstance", 0L);
        assertThat(genresAfter(savedBook("A", null, List.of("Fiction")), List.of("Solarpunk")))
                .containsExactly("Solarpunk", "Books");
    }

    private List<String> genresAfter(String bookId, List<String> genres) {
        return bookAdminService.updateBook(bookId, bookUpdate(null, null, genres, null, null)).genres();
    }

    private String savedBook(String title, String authorId, List<String> genres) {
        return bookAdminService.addBook(
                book(title, BookType.BOOKS, authorId, authorId == null ? true : null, genres, null)).bookId();
    }

    private List<SyncTarget> targets() {
        return mongoTemplate.findAll(SyncLog.class).stream().map(SyncLog::getTarget).toList();
    }

    private SyncLog event(SyncTarget target) {
        return mongoTemplate.findOne(Query.query(Criteria.where("target").is(target)), SyncLog.class);
    }

    private BookUpdateRequest bookUpdate(String title, String authorId, List<String> genres, Integer pages,
                                         List<String> remove) {
        return new BookUpdateRequest(title, authorId, null, null, genres, null, null, null, null, pages,
                null, null, null, null, null, null, null, null, null, remove);
    }

    private AuthorUpdateRequest authorUpdate(String name, LocalDate died, String country, List<String> remove) {
        return new AuthorUpdateRequest(name, null, null, null, died, null, country, remove);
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
